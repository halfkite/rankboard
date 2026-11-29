package cn.bamgdam.rankboard;

//#if MC >= 12105
import java.net.URI;
//#endif
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;

final class TextCompat {
    private TextCompat() { }

    //#if MC >= 12105
    static Style interactive(Style style, String command, Component hoverText) {
        return style.withClickEvent(new ClickEvent.RunCommand(command))
                .withHoverEvent(new HoverEvent.ShowText(hoverText));
    }

    static Style suggest(Style style, String command, Component hoverText) {
        return style.withClickEvent(new ClickEvent.SuggestCommand(command))
                .withHoverEvent(new HoverEvent.ShowText(hoverText));
    }

    static Style openUrl(Style style, String url, Component hoverText) {
        return style.withClickEvent(new ClickEvent.OpenUrl(URI.create(url)))
                .withHoverEvent(new HoverEvent.ShowText(hoverText));
    }
    //#else
    //$$ static Style interactive(Style style, String command, Component hoverText) {
    //$$     return style.withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))
    //$$             .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, hoverText));
    //$$ }
    //$$
    //$$ static Style suggest(Style style, String command, Component hoverText) {
    //$$     return style.withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, command))
    //$$             .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, hoverText));
    //$$ }
    //$$
    //$$ static Style openUrl(Style style, String url, Component hoverText) {
    //$$     return style.withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, url))
    //$$             .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, hoverText));
    //$$ }
    //#endif
}
