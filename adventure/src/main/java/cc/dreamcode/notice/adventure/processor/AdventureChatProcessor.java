package cc.dreamcode.notice.adventure.processor;

import cc.dreamcode.notice.Notice;
import cc.dreamcode.notice.NoticeAudience;
import cc.dreamcode.notice.NoticeType;
import cc.dreamcode.notice.processor.NoticeProcessor;
import cc.dreamcode.utilities.StringUtil;
import cc.dreamcode.utilities.adventure.AdventureUtil;
import cc.dreamcode.utilities.adventure.TranslationUtil;
import eu.okaeri.placeholders.ast.EvaluationResult;
import eu.okaeri.placeholders.context.PlaceholderContext;
import eu.okaeri.placeholders.message.CompiledMessage;
import lombok.NonNull;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class AdventureChatProcessor implements NoticeProcessor<Audience> {

    private static final Pattern NEWLINE_PATTERN = Pattern.compile("(?i)" + Pattern.quote(Notice.LINE_SEPARATOR) + "|\\{newline\\}");
    private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("\\{(?<field>[^}]+)}|%(?<percent>[a-zA-Z0-9_.-]+)%");

    @Override
    public boolean supports(@NonNull NoticeType noticeType) {
        String type = noticeType.getName().toUpperCase();
        return "CHAT".equals(type) || "MESSAGE".equals(type) || "SIDEBAR".equals(type);
    }

    @Override
    public void process(@NonNull Notice<?> notice, @NonNull NoticeAudience<Audience> audience, @NonNull Locale locale, @NonNull Map<String, Object> replacements) {
        Audience handler = audience.getHandler();
        if (handler == null) {
            return;
        }

        List<String> textLines = notice.getText();
        if (textLines == null || textLines.isEmpty()) {
            return;
        }

        Map<String, Object> effectiveReplacements = new HashMap<>();
        if (notice.getReplacements() != null && !notice.getReplacements().isEmpty()) {
            effectiveReplacements.putAll(notice.getReplacements());
        }
        if (replacements != null && !replacements.isEmpty()) {
            effectiveReplacements.putAll(replacements);
        }

        for (String rawLine : textLines) {
            Component component = AdventureUtil.component(rawLine);
            Component template = component.replaceText(builder -> builder
                    .match(NEWLINE_PATTERN)
                    .replacement(Component.newline()));
            Component translated = TranslationUtil.render(template, locale);

            if (effectiveReplacements.isEmpty()) {
                handler.sendMessage(translated);
                continue;
            }

            Map<String, Object> normalized = new HashMap<>();
            for (Map.Entry<String, Object> entry : effectiveReplacements.entrySet()) {
                String key = entry.getKey();
                if ((key.startsWith("{") && key.endsWith("}")) || (key.startsWith("%") && key.endsWith("%"))) {
                    key = key.substring(1, key.length() - 1);
                }
                normalized.put(key, entry.getValue());
            }

            CompiledMessage compiledMessage = CompiledMessage.of(locale, rawLine);
            PlaceholderContext context = StringUtil.getPlaceholders().context(compiledMessage);
            context.with(normalized);
            Map<String, EvaluationResult> fieldResults = context.renderFieldResults();

            Component rendered = replaceClickEvents(translated, fieldResults, normalized).replaceText(builder -> builder
                    .match(PLACEHOLDER_PATTERN)
                    .replacement((result, input) -> {
                        String field = result.group("field");
                        if (field != null) {
                            EvaluationResult eval = fieldResults.get(field);
                            if (eval instanceof EvaluationResult.Value) {
                                Object raw = normalized.get(field);
                                if (raw instanceof ComponentLike cl) {
                                    return cl.asComponent();
                                }
                                return Component.text(eval.format());
                            } else if (eval instanceof EvaluationResult.NullValue) {
                                return Component.empty();
                            }

                            Object raw = normalized.get(field);
                            if (raw instanceof ComponentLike cl) {
                                return cl.asComponent();
                            }
                            if (raw != null) {
                                return Component.text(String.valueOf(raw));
                            }
                            return Component.text(result.group());
                        }

                        String percent = result.group("percent");
                        Object raw = normalized.get(percent);
                        if (raw instanceof ComponentLike cl) {
                            return cl.asComponent();
                        }
                        if (raw != null) {
                            return Component.text(String.valueOf(raw));
                        }
                        return Component.text(result.group());
                    }));

            handler.sendMessage(rendered);
        }
    }

    private Component replaceClickEvents(Component component, Map<String, EvaluationResult> fieldResults, Map<String, Object> normalized) {
        Component result = component;
        ClickEvent<?> clickEvent = result.clickEvent();
        if (clickEvent != null) {
            String original = extractClickValue(clickEvent);
            if (original != null && (original.indexOf('{') >= 0 || original.indexOf('%') >= 0)) {
                String replaced = replacePlaceholdersInText(original, fieldResults, normalized);
                if (!original.equals(replaced)) {
                    ClickEvent<?> updatedEvent = createClickEvent(clickEvent.action().toString().toUpperCase(Locale.ROOT), replaced);
                    if (updatedEvent != null) {
                        result = result.clickEvent(updatedEvent);
                    }
                }
            }
        }

        List<Component> children = result.children();
        if (!children.isEmpty()) {
            List<Component> updatedChildren = null;
            for (int i = 0; i < children.size(); i++) {
                Component child = children.get(i);
                Component updated = replaceClickEvents(child, fieldResults, normalized);
                if (updated != child) {
                    if (updatedChildren == null) {
                        updatedChildren = new ArrayList<>(children);
                    }
                    updatedChildren.set(i, updated);
                }
            }
            if (updatedChildren != null) {
                result = result.children(updatedChildren);
            }
        }
        return result;
    }

    private String replacePlaceholdersInText(String input, Map<String, EvaluationResult> fieldResults, Map<String, Object> normalized) {
        Matcher matcher = PLACEHOLDER_PATTERN.matcher(input);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            String field = matcher.group("field");
            String replacement;
            if (field != null) {
                replacement = resolvePlaceholderAsString(field, fieldResults, normalized, matcher.group());
            } else {
                Object raw = normalized.get(matcher.group("percent"));
                if (raw instanceof ComponentLike cl) {
                    replacement = PlainTextComponentSerializer.plainText().serialize(cl.asComponent());
                } else if (raw != null) {
                    replacement = String.valueOf(raw);
                } else {
                    replacement = matcher.group();
                }
            }
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    private String resolvePlaceholderAsString(String content, Map<String, EvaluationResult> fieldResults, Map<String, Object> normalized, String fallback) {
        EvaluationResult eval = fieldResults.get(content);
        if (eval instanceof EvaluationResult.Value) {
            Object raw = normalized.get(content);
            if (raw instanceof ComponentLike cl) {
                return PlainTextComponentSerializer.plainText().serialize(cl.asComponent());
            }
            return eval.format();
        } else if (eval instanceof EvaluationResult.NullValue) {
            return "";
        }
        Object raw = normalized.get(content);
        if (raw instanceof ComponentLike cl) {
            return PlainTextComponentSerializer.plainText().serialize(cl.asComponent());
        }
        if (raw != null) {
            return String.valueOf(raw);
        }
        return fallback;
    }

    private static String extractClickValue(ClickEvent<?> clickEvent) {
        try {
            ClickEvent.Payload payload = clickEvent.payload();
            if (payload instanceof ClickEvent.Payload.Text text) {
                return text.value();
            }
        } catch (NoSuchMethodError | NoClassDefFoundError ignored) {
            try {
                Object value = clickEvent.getClass().getMethod("value").invoke(clickEvent);
                return value != null ? value.toString() : null;
            } catch (ReflectiveOperationException ignoredReflection) {
            }
        }
        return null;
    }

    private static ClickEvent<?> createClickEvent(String actionName, String value) {
        return switch (actionName) {
            case "OPEN_URL" -> ClickEvent.openUrl(value);
            case "OPEN_FILE" -> ClickEvent.openFile(value);
            case "RUN_COMMAND" -> ClickEvent.runCommand(value);
            case "SUGGEST_COMMAND" -> ClickEvent.suggestCommand(value);
            case "COPY_TO_CLIPBOARD" -> ClickEvent.copyToClipboard(value);
            default -> null;
        };
    }
}
