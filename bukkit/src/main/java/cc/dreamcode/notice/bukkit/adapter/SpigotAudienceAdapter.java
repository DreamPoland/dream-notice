package cc.dreamcode.notice.bukkit.adapter;

import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.inventory.Book;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.KeybindComponent;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.TranslationArgument;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.title.Title;
import net.md_5.bungee.api.ChatColor;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.chat.hover.content.Text;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@RequiredArgsConstructor
public class SpigotAudienceAdapter implements Audience {

    private final CommandSender sender;
    private static final Map<UUID, org.bukkit.boss.BossBar> ACTIVE_BOSS_BARS = new ConcurrentHashMap<>();

    @Override
    public void sendMessage(@NonNull Component message) {
        try {
            CommandSender.Spigot spigot = this.sender.spigot();
            if (spigot != null) {
                spigot.sendMessage(toBungee(message));
                return;
            }
        } catch (Throwable ignored) {
        }
        String legacy = LegacyComponentSerializer.legacySection().serialize(message);
        this.sender.sendMessage(legacy);
    }

    @Override
    public void sendActionBar(@NonNull Component message) {
        if (this.sender instanceof Player player) {
            try {
                Player.Spigot spigot = player.spigot();
                if (spigot != null) {
                    spigot.sendMessage(ChatMessageType.ACTION_BAR, toBungee(message));
                    return;
                }
            } catch (Throwable ignored) {
            }
        }
        this.sendMessage(message);
    }

    @Override
    public void showTitle(@NonNull Title title) {
        if (this.sender instanceof Player player) {
            String titleText = LegacyComponentSerializer.legacySection().serialize(title.title());
            String subtitleText = LegacyComponentSerializer.legacySection().serialize(title.subtitle());

            Title.Times times = title.times();
            int fadeIn = times != null ? (int) (times.fadeIn().toMillis() / 50L) : 10;
            int stay = times != null ? (int) (times.stay().toMillis() / 50L) : 70;
            int fadeOut = times != null ? (int) (times.fadeOut().toMillis() / 50L) : 20;

            try {
                player.sendTitle(titleText, subtitleText, fadeIn, stay, fadeOut);
            } catch (Throwable t) {
                try {
                    player.sendTitle(titleText, subtitleText);
                } catch (Throwable ignored) {
                }
            }
        }
    }

    @Override
    public void clearTitle() {
        if (this.sender instanceof Player player) {
            try {
                player.sendTitle("", "", 0, 0, 0);
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    public void resetTitle() {
        if (this.sender instanceof Player player) {
            try {
                player.resetTitle();
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    public void sendPlayerListHeaderAndFooter(@NonNull Component header, @NonNull Component footer) {
        if (this.sender instanceof Player player) {
            String headerText = LegacyComponentSerializer.legacySection().serialize(header);
            String footerText = LegacyComponentSerializer.legacySection().serialize(footer);
            try {
                player.setPlayerListHeaderFooter(headerText, footerText);
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    public void playSound(@NonNull Sound sound) {
        if (this.sender instanceof Player player) {
            String soundName = sound.name().value();
            try {
                org.bukkit.Sound bukkitSound = org.bukkit.Sound.valueOf(soundName.toUpperCase().replace('.', '_'));
                player.playSound(player.getLocation(), bukkitSound, sound.volume(), sound.pitch());
            } catch (Throwable t) {
                try {
                    player.playSound(player.getLocation(), sound.name().asString(), sound.volume(), sound.pitch());
                } catch (Throwable ignored) {
                }
            }
        }
    }

    @Override
    public void playSound(@NonNull Sound sound, double x, double y, double z) {
        if (this.sender instanceof Player player) {
            Location loc = new Location(player.getWorld(), x, y, z);
            String soundName = sound.name().value();
            try {
                org.bukkit.Sound bukkitSound = org.bukkit.Sound.valueOf(soundName.toUpperCase().replace('.', '_'));
                player.playSound(loc, bukkitSound, sound.volume(), sound.pitch());
            } catch (Throwable t) {
                try {
                    player.playSound(loc, sound.name().asString(), sound.volume(), sound.pitch());
                } catch (Throwable ignored) {
                }
            }
        }
    }

    @Override
    public void openBook(@NonNull Book book) {
        if (this.sender instanceof Player player) {
            try {
                ItemStack item = new ItemStack(Material.WRITTEN_BOOK);
                BookMeta meta = (BookMeta) item.getItemMeta();
                if (meta != null) {
                    meta.setTitle(LegacyComponentSerializer.legacySection().serialize(book.title()));
                    meta.setAuthor(LegacyComponentSerializer.legacySection().serialize(book.author()));
                    BookMeta.Spigot bookSpigot = meta.spigot();
                    for (Component page : book.pages()) {
                        if (bookSpigot != null) {
                            bookSpigot.addPage(new BaseComponent[]{toBungee(page)});
                        } else {
                            meta.addPage(LegacyComponentSerializer.legacySection().serialize(page));
                        }
                    }
                    item.setItemMeta(meta);
                }
                player.openBook(item);
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    public void showBossBar(@NonNull BossBar bar) {
        if (this.sender instanceof Player player) {
            try {
                String title = LegacyComponentSerializer.legacySection().serialize(bar.name());
                BarColor color;
                try {
                    color = BarColor.valueOf(bar.color().name().toUpperCase());
                } catch (Throwable t) {
                    color = BarColor.WHITE;
                }

                BarStyle style = BarStyle.SOLID;
                try {
                    style = BarStyle.valueOf(bar.overlay().name().toUpperCase());
                } catch (Throwable ignored) {
                }

                org.bukkit.boss.BossBar bukkitBar = Bukkit.createBossBar(title, color, style);
                bukkitBar.setProgress(Math.max(0.0, Math.min(1.0, bar.progress())));
                bukkitBar.addPlayer(player);
                bukkitBar.show();

                org.bukkit.boss.BossBar previous = ACTIVE_BOSS_BARS.put(player.getUniqueId(), bukkitBar);
                if (previous != null) {
                    previous.removeAll();
                }
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    public void hideBossBar(@NonNull BossBar bar) {
        if (this.sender instanceof Player player) {
            org.bukkit.boss.BossBar bukkitBar = ACTIVE_BOSS_BARS.remove(player.getUniqueId());
            if (bukkitBar != null) {
                bukkitBar.removePlayer(player);
            }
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
