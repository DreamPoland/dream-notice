package cc.dreamcode.notice.bungee.adapter;

import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.KeybindComponent;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.TranslationArgument;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.title.Title;
import net.md_5.bungee.api.ChatColor;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.CommandSender;
import net.md_5.bungee.api.ProxyServer;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.chat.hover.content.Text;
import net.md_5.bungee.api.connection.ProxiedPlayer;

import java.util.Locale;

@RequiredArgsConstructor
public class BungeeAudienceAdapter implements Audience {

    private final CommandSender sender;

    @Override
    public void sendMessage(@NonNull Component message) {
        this.sender.sendMessage(new BaseComponent[]{toBungee(message)});
    }

    @Override
    public void sendActionBar(@NonNull Component message) {
        BaseComponent[] components = new BaseComponent[]{toBungee(message)};
        if (this.sender instanceof ProxiedPlayer player) {
            player.sendMessage(ChatMessageType.ACTION_BAR, components);
            return;
        }
        this.sender.sendMessage(components);
    }

    @Override
    public void showTitle(@NonNull Title title) {
        if (this.sender instanceof ProxiedPlayer player) {
            BaseComponent[] titleComponents = new BaseComponent[]{toBungee(title.title())};
            BaseComponent[] subtitleComponents = new BaseComponent[]{toBungee(title.subtitle())};

            Title.Times times = title.times();
            int fadeIn = times != null ? (int) (times.fadeIn().toMillis() / 50L) : 10;
            int stay = times != null ? (int) (times.stay().toMillis() / 50L) : 70;
            int fadeOut = times != null ? (int) (times.fadeOut().toMillis() / 50L) : 20;

            ProxyServer proxy = ProxyServer.getInstance();
            if (proxy != null) {
                net.md_5.bungee.api.Title bTitle = proxy.createTitle();
                if (bTitle != null) {
                    bTitle.title(titleComponents);
                    bTitle.subTitle(subtitleComponents);
                    bTitle.fadeIn(fadeIn);
                    bTitle.stay(stay);
                    bTitle.fadeOut(fadeOut);
                    bTitle.send(player);
                }
            }
        }
    }

    @Override
    public void clearTitle() {
        if (this.sender instanceof ProxiedPlayer player) {
            ProxyServer proxy = ProxyServer.getInstance();
            if (proxy != null) {
                net.md_5.bungee.api.Title bTitle = proxy.createTitle();
                if (bTitle != null) {
                    bTitle.clear();
                    bTitle.send(player);
                }
            }
        }
    }

    @Override
    public void resetTitle() {
        if (this.sender instanceof ProxiedPlayer player) {
            ProxyServer proxy = ProxyServer.getInstance();
            if (proxy != null) {
                net.md_5.bungee.api.Title bTitle = proxy.createTitle();
                if (bTitle != null) {
                    bTitle.reset();
                    bTitle.send(player);
                }
            }
        }
    }

    @Override
    public void sendPlayerListHeaderAndFooter(@NonNull Component header, @NonNull Component footer) {
        if (this.sender instanceof ProxiedPlayer player) {
            player.setTabHeader(new BaseComponent[]{toBungee(header)}, new BaseComponent[]{toBungee(footer)});
        }
    }

    private static BaseComponent toBungee(@NonNull Component component) {
        BaseComponent bungee;
        if (component instanceof net.kyori.adventure.text.TextComponent tc) {
            bungee = new TextComponent(tc.content());
        } else if (component instanceof TranslatableComponent tr) {
            net.md_5.bungee.api.chat.TranslatableComponent translatable = new net.md_5.bungee.api.chat.TranslatableComponent(tr.key());
            for (TranslationArgument arg : tr.arguments()) {
                translatable.addWith(toBungee(arg.asComponent()));
            }
            bungee = translatable;
        } else if (component instanceof KeybindComponent kb) {
            bungee = new net.md_5.bungee.api.chat.KeybindComponent(kb.keybind());
        } else {
            bungee = new TextComponent(PlainTextComponentSerializer.plainText().serialize(component));
        }

        TextColor color = component.color();
        if (color != null) {
            if (color instanceof NamedTextColor named) {
                bungee.setColor(ChatColor.of(named.toString().toUpperCase(Locale.ROOT)));
            } else {
                bungee.setColor(ChatColor.of(color.asHexString()));
            }
        }

        if (component.decoration(TextDecoration.BOLD) != TextDecoration.State.NOT_SET) {
            bungee.setBold(component.decoration(TextDecoration.BOLD) == TextDecoration.State.TRUE);
        }
        if (component.decoration(TextDecoration.ITALIC) != TextDecoration.State.NOT_SET) {
            bungee.setItalic(component.decoration(TextDecoration.ITALIC) == TextDecoration.State.TRUE);
        }
        if (component.decoration(TextDecoration.UNDERLINED) != TextDecoration.State.NOT_SET) {
            bungee.setUnderlined(component.decoration(TextDecoration.UNDERLINED) == TextDecoration.State.TRUE);
        }
        if (component.decoration(TextDecoration.STRIKETHROUGH) != TextDecoration.State.NOT_SET) {
            bungee.setStrikethrough(component.decoration(TextDecoration.STRIKETHROUGH) == TextDecoration.State.TRUE);
        }
        if (component.decoration(TextDecoration.OBFUSCATED) != TextDecoration.State.NOT_SET) {
            bungee.setObfuscated(component.decoration(TextDecoration.OBFUSCATED) == TextDecoration.State.TRUE);
        }

        String insertion = component.insertion();
        if (insertion != null) {
            bungee.setInsertion(insertion);
        }

        Key font = component.font();
        if (font != null) {
            bungee.setFont(font.asString());
        }

        ClickEvent<?> clickEvent = component.clickEvent();
        if (clickEvent != null) {
            String value = extractClickValue(clickEvent);
            if (value != null) {
                try {
                    net.md_5.bungee.api.chat.ClickEvent.Action action = net.md_5.bungee.api.chat.ClickEvent.Action.valueOf(
                            clickEvent.action().toString().toUpperCase(Locale.ROOT)
                    );
                    bungee.setClickEvent(new net.md_5.bungee.api.chat.ClickEvent(action, value));
                } catch (IllegalArgumentException ignored) {
                }
            }
        }

        HoverEvent<?> hoverEvent = component.hoverEvent();
        if (hoverEvent != null && hoverEvent.action() == HoverEvent.Action.SHOW_TEXT && hoverEvent.value() instanceof Component hoverComponent) {
            bungee.setHoverEvent(new net.md_5.bungee.api.chat.HoverEvent(
                    net.md_5.bungee.api.chat.HoverEvent.Action.SHOW_TEXT,
                    new Text(new BaseComponent[]{toBungee(hoverComponent)})
            ));
        }

        for (Component child : component.children()) {
            bungee.addExtra(toBungee(child));
        }

        return bungee;
    }

    private static String extractClickValue(@NonNull ClickEvent<?> clickEvent) {
        try {
            ClickEvent.Payload payload = clickEvent.payload();
            if (payload instanceof ClickEvent.Payload.Text text) {
                return text.value();
            }
            if (payload instanceof ClickEvent.Payload.Int integer) {
                return String.valueOf(integer.integer());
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
}
