package cc.dreamcode.notice.bungee;

import cc.dreamcode.notice.Notice;
import cc.dreamcode.notice.NoticeScheduler;
import cc.dreamcode.notice.bungee.adapter.BungeeAudienceAdapter;
import net.kyori.adventure.text.Component;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.CommandSender;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.connection.ProxiedPlayer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

public class BungeeNoticeTest {

    private BungeeNoticeProvider<BungeeConfig> provider;
    private BungeeConfig config;

    public static class BungeeConfig {
        public Notice<?> chatNotice = Notice.chat("Bungee hello {player}");
        public Notice<?> actionbarNotice = Notice.actionbar("Bungee action {player}");
    }

    @BeforeEach
    void setUp() {
        this.config = new BungeeConfig();
        this.provider = BungeeNoticeProvider.create(this.config, (NoticeScheduler) Runnable::run);
    }

    @Test
    void testBungeeNoticeAudienceWithConsole() {
        CommandSender console = mock(CommandSender.class);
        when(console.getName()).thenReturn("CONSOLE");

        BungeeNoticeAudience audience = new BungeeNoticeAudience(console);
        assertEquals("CONSOLE", audience.getName());
        assertNotNull(audience.asAdventureAudience());

        this.provider.builder()
                .target(console)
                .notice(c -> c.chatNotice)
                .with("player", "ConsoleAdmin")
                .send();

        verify(console, atLeastOnce()).sendMessage(any(BaseComponent[].class));
    }

    @Test
    void testBungeeNoticeAudienceWithPlayer() {
        ProxiedPlayer player = mock(ProxiedPlayer.class);
        when(player.getName()).thenReturn("BungeePlayer");
        when(player.getLocale()).thenReturn(Locale.ENGLISH);

        BungeeNoticeAudience audience = new BungeeNoticeAudience(player);
        assertEquals("BungeePlayer", audience.getName());
        assertEquals(Locale.ENGLISH, audience.getLocale());

        this.provider.builder()
                .player(player)
                .notice(c -> c.chatNotice)
                .with("player", "BungeePlayer")
                .send();

        verify(player, atLeastOnce()).sendMessage(any(BaseComponent[].class));
    }

    @Test
    void testBungeeAudienceAdapterDirectly() {
        CommandSender sender = mock(CommandSender.class);
        BungeeAudienceAdapter adapter = new BungeeAudienceAdapter(sender);

        adapter.sendMessage(Component.text("Hello Bungee"));
        verify(sender).sendMessage(any(BaseComponent[].class));

        ProxiedPlayer player = mock(ProxiedPlayer.class);
        BungeeAudienceAdapter playerAdapter = new BungeeAudienceAdapter(player);

        playerAdapter.sendActionBar(Component.text("ActionBar Bungee"));
        verify(player).sendMessage(any(ChatMessageType.class), any(BaseComponent[].class));

        playerAdapter.sendPlayerListHeaderAndFooter(Component.text("Top"), Component.text("Bottom"));
        verify(player).setTabHeader(any(BaseComponent[].class), any(BaseComponent[].class));
    }

    @Test
    void testCreateStaticFactory() {
        BungeeNoticeProvider<BungeeConfig> created = BungeeNoticeProvider.create(this.config, (NoticeScheduler) Runnable::run);
        assertNotNull(created);
        assertNotNull(created.getNoticeExecutor());
        assertSame(this.config, created.getMessageConfig());
    }

    @Test
    void testWithOnBungeeNotice() {
        BungeeNotice notice = BungeeNotice.chat("Hello {player}!");
        BungeeNotice replaced = notice.with("player", "Alice");
        assertNotNull(replaced);
        assertEquals(java.util.Collections.singletonList("Hello {player}!"), replaced.getText());
        assertEquals("Alice", replaced.getReplacements().get("player"));
    }

    @Test
    void testLineSeparatorOnBungeeNotice() {
        assertEquals("%NEWLINE%", BungeeNotice.lineSeparator());
    }

    @Test
    void testChatWithNewlinePlaceholder() {
        BungeeNotice notice = BungeeNotice.chat("Line 1%NEWLINE%Line 2");
        assertEquals(java.util.Arrays.asList("Line 1", "Line 2"), notice.getText());
    }

    @Test
    void testTitleWithNewlinePlaceholder() {
        BungeeNotice title = BungeeNotice.title("Title%NEWLINE%Subtitle");
        assertEquals(cc.dreamcode.notice.NoticeType.TITLE_SUBTITLE, title.getNoticeType());
        assertEquals("Title", title.getTitle());
        assertEquals("Subtitle", title.getSubtitle());
    }

    @Test
    void testUrlOnBungeeNotice() {
        BungeeNotice notice = BungeeNotice.chat("Click here!").url("https://dreamcode.cc");
        assertNotNull(notice);
        assertEquals(java.util.Collections.singletonList("<click:open_url:'https://dreamcode.cc'>Click here!</click>"), notice.getText());
    }

    @Test
    void testBungeeAudienceAdapterPreservesClickAndHoverEvents() {
        CommandSender sender = mock(CommandSender.class);
        BungeeAudienceAdapter adapter = new BungeeAudienceAdapter(sender);

        Component component = cc.dreamcode.utilities.adventure.AdventureUtil.component(
                "<hover:show_text:'&aOtworz panel'><click:run_command:'/helpop panel'>&8(&fKliknij, aby otworzyć &6panel zgłoszeń&8)</click></hover>"
        );
        adapter.sendMessage(component);

        org.mockito.ArgumentCaptor<BaseComponent[]> captor = org.mockito.ArgumentCaptor.forClass(BaseComponent[].class);
        verify(sender).sendMessage(captor.capture());

        BaseComponent[] sent = captor.getValue();
        assertNotNull(sent);
        assertEquals(1, sent.length);
        assertEquals("(Kliknij, aby otworzyć panel zgłoszeń)", BaseComponent.toPlainText(sent));

        net.md_5.bungee.api.chat.ClickEvent clickEvent = findBungeeClickEvent(sent[0]);
        assertNotNull(clickEvent);
        assertEquals(net.md_5.bungee.api.chat.ClickEvent.Action.RUN_COMMAND, clickEvent.getAction());
        assertEquals("/helpop panel", clickEvent.getValue());

        net.md_5.bungee.api.chat.HoverEvent hoverEvent = findBungeeHoverEvent(sent[0]);
        assertNotNull(hoverEvent);
        assertEquals(net.md_5.bungee.api.chat.HoverEvent.Action.SHOW_TEXT, hoverEvent.getAction());
    }

    private static net.md_5.bungee.api.chat.ClickEvent findBungeeClickEvent(BaseComponent component) {
        if (component.getClickEvent() != null) {
            return component.getClickEvent();
        }
        if (component.getExtra() != null) {
            for (BaseComponent child : component.getExtra()) {
                net.md_5.bungee.api.chat.ClickEvent found = findBungeeClickEvent(child);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static net.md_5.bungee.api.chat.HoverEvent findBungeeHoverEvent(BaseComponent component) {
        if (component.getHoverEvent() != null) {
            return component.getHoverEvent();
        }
        if (component.getExtra() != null) {
            for (BaseComponent child : component.getExtra()) {
                net.md_5.bungee.api.chat.HoverEvent found = findBungeeHoverEvent(child);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}
