package cr7.mentality.kitty.display.mainmenu.tabs;

import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.client.localization.Localization;
import cr7.mentality.auxiliary.render.Render2D;
import cr7.mentality.auxiliary.render.renders.font.Fonts;
import cr7.mentality.auxiliary.render.renders.font.IconUse;
import cr7.mentality.auxiliary.client.clients.Skins;
import cr7.mentality.kitty.display.mainmenu.PanelLapState;
import cr7.mentality.kitty.sosiski.account.AccountManager;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

import java.util.List;
import java.util.stream.Collectors;

public class AccountsTab extends PanelTab {
    private static final int CARD_BG_INACTIVE = 0xFF111218;
    private static final int CARD_BG_ACTIVE_BASE = 0xFF181A26;

    private long lastAccountClickTime = 0;
    private String lastClickedAccount = "";

    public AccountsTab() {
        super(PanelLapState.Tab.ACCOUNTS, "Accounts", IconUse.PLAYER);
    }

    @Override
    public void open(PanelLapState state) {
        state.openAccountsTab();
    }

    @Override
    public void render(PanelLapState state, float startX, float startY, float totalWidth, float totalHeight, int mouseX, int mouseY, float alpha) {
        float currentScroll = state.getScrollOffset();
        float topY = startY - currentScroll;
        float addBtnH = 15.0F;

        float addAnim = state.getAccountAddAnim().getValue();
        float baseBtnW = 60.0F;
        float expandedW = 150.0F;
        float currentBarW = baseBtnW + (expandedW - baseBtnW) * addAnim;
        boolean isAddOpen = state.isAccountAddOpen() || addAnim > 0.05F;

        if (!isAddOpen) {
            boolean addHover = mouseX >= startX && mouseX <= startX + baseBtnW && mouseY >= topY && mouseY <= topY + addBtnH;
            Render2D.drawRoundedRect(startX, topY, baseBtnW, addBtnH, 3.0F, ColorUtil.multiplyAlpha(addHover ? Theme.getAccentColor() : 0x40181A26, alpha));
            Fonts.drawIcon(IconUse.ADD, startX + 5.0F, topY + 3.5F, 8.0F, ColorUtil.multiplyAlpha(ColorUtil.WHITE, alpha));
            Fonts.drawString(Fonts.SF_MEDIUM, Localization.get("Add"), startX + 15.0F, topY + 3.5F, 8.0F, ColorUtil.multiplyAlpha(ColorUtil.WHITE, alpha));
        } else {
            Render2D.drawRoundedRect(startX, topY, currentBarW, addBtnH, 3.5F, ColorUtil.multiplyAlpha(Theme.getAccentColor(), alpha * 0.17F));
            Render2D.pushScissor(startX, topY, currentBarW - 18.0F, addBtnH);
            boolean blink = (System.currentTimeMillis() / 450) % 2 == 0;
            String text = state.getAccountAddQuery();
            String display = text.isEmpty() ? Localization.get("Nickname...") : text + (blink ? "|" : "");
            Fonts.drawString(Fonts.SF_MEDIUM, display, startX + 5.0F, topY + 3.5F, 8.0F, ColorUtil.multiplyAlpha(text.isEmpty() ? 0xFF606272 : 0xFFFFFFFF, alpha));
            Render2D.popScissor();

            if (addAnim > 0.7F) {
                float iconX = startX + currentBarW - 13.0F;
                float iconY = topY + 3.5F;
                boolean iconHover = mouseX >= iconX - 2 && mouseX <= iconX + 11 && mouseY >= topY && mouseY <= topY + addBtnH;
                Fonts.drawIcon(IconUse.ADDFRIEND, iconX, iconY, 8.0F, ColorUtil.multiplyAlpha(iconHover ? 0xFF10B981 : Theme.getAccentColor(), alpha * addAnim));
            }
        }

        float cardStartY = topY + addBtnH + 5.0F;
        float colWidth = (totalWidth - 5) / 2.0F;
        float col1Y = cardStartY, col2Y = cardStartY;
        float cardH = 24.0F;

        String query = state.getSearchQuery().trim().toLowerCase();
        List<String> accounts = AccountManager.getInstance().getSortedAccounts().stream()
                .filter(name -> query.isEmpty() || name.toLowerCase().contains(query))
                .collect(Collectors.toList());

        String currentName = mc.getUser().getName();

        for (String acc : accounts) {
            boolean isCol1 = col1Y <= col2Y;
            float accX = isCol1 ? startX : startX + colWidth + 5;
            float accY = isCol1 ? col1Y : col2Y;

            boolean isActive = acc.equalsIgnoreCase(currentName);
            boolean isFav = AccountManager.getInstance().isFavorite(acc);
            boolean inVisibleArea = mouseY >= startY && mouseY <= startY + totalHeight;
            boolean hovered = inVisibleArea && mouseX >= accX && mouseX <= accX + colWidth && mouseY >= accY && mouseY <= accY + cardH;

            int cardBg = isActive ? ColorUtil.lerp(CARD_BG_ACTIVE_BASE, Theme.getAccentColor(), 0.28F) : (isFav ? ColorUtil.lerp(CARD_BG_INACTIVE, 0xFF3D3210, 0.45F) : (hovered ? 0xFF191B24 : CARD_BG_INACTIVE));
            float cardAlpha = isActive ? 0.75F : (isFav ? 0.65F : 0.45F);
            Render2D.drawRoundedRect(accX, accY, colWidth, cardH, 4.0F, ColorUtil.multiplyAlpha(cardBg, alpha * cardAlpha));

            if (isActive) {
                Render2D.drawRoundedOutline(accX, accY, colWidth, cardH, 4.0F, 1.0F, ColorUtil.multiplyAlpha(Theme.getAccentColor(), alpha * 0.9F));
            }

            Identifier skinTexture = Skins.getSkin(acc);
            Render2D.drawHead(skinTexture, accX + 3.5F, accY + 3.5F, 17.0F, 3.0F, ColorUtil.multiplyAlpha(0xFFFFFFFF, alpha));

            String displayName = Fonts.SF_MEDIUM.trimToWidth(acc, colWidth - 66.0F, 9.5F);
            Fonts.drawString(Fonts.SF_MEDIUM, displayName, accX + 24.0F, accY + 6.5F, 9.5F, ColorUtil.multiplyAlpha(isActive ? ColorUtil.WHITE : (isFav ? 0xFFFFF1AA : Theme.TEXT_MAIN), alpha));

            float starX = accX + colWidth - 38.0F, starY = accY + 7.0F;
            boolean starHover = mouseX >= starX && mouseX <= starX + 10.0F && mouseY >= starY && mouseY <= starY + 12.0F;
            Fonts.drawIcon(IconUse.STAR, starX, starY, 9.0F, ColorUtil.multiplyAlpha(isFav ? 0xFFFFD700 : (starHover ? 0xFFFFF275 : Theme.TEXT_MUTED), alpha));

            float linkX = accX + colWidth - 25.0F, linkY = accY + 7.0F;
            boolean linkHover = mouseX >= linkX && mouseX <= linkX + 10.0F && mouseY >= linkY && mouseY <= linkY + 12.0F;
            Fonts.drawIcon(IconUse.LINK, linkX, linkY, 9.0F, ColorUtil.multiplyAlpha(linkHover ? Theme.getAccentColor() : Theme.TEXT_MUTED, alpha));

            float crossX = accX + colWidth - 13.0F, crossY = accY + 7.0F;
            boolean crossHover = mouseX >= crossX && mouseX <= crossX + 10.0F && mouseY >= crossY && mouseY <= crossY + 12.0F;
            Fonts.drawIcon(IconUse.CROSS, crossX, crossY, 9.0F, ColorUtil.multiplyAlpha(crossHover ? 0xFFEF4444 : Theme.TEXT_MUTED, alpha));

            if (isCol1) col1Y += cardH + 4.0F;
            else col2Y += cardH + 4.0F;
        }

        float totalContentH = Math.max(col1Y, col2Y) + currentScroll - startY;
        state.setMaxScroll(Math.max(0.0F, totalContentH - totalHeight + 10.0F));
    }

    @Override
    public boolean mouseClicked(PanelLapState state, float startX, float contentYStart, float totalWidth, float totalHeight, int mouseX, int mouseY, int button) {
        float currentScroll = state.getScrollOffset();
        float topY = contentYStart - currentScroll;
        float addBtnH = 15.0F;
        float addAnim = state.getAccountAddAnim().getValue();
        float baseBtnW = 60.0F;
        float currentBarW = baseBtnW + (150.0F - baseBtnW) * addAnim;

        if (mouseX >= startX && mouseX <= startX + currentBarW && mouseY >= topY && mouseY <= topY + addBtnH) {
            if (!state.isAccountAddOpen()) {
                state.setAccountAddOpen(true);
                state.setAccountAddQuery("");
            } else {
                float iconX = startX + currentBarW - 13.0F;
                if (mouseX >= iconX - 4.0F) {
                    String name = state.getAccountAddQuery().trim();
                    if (!name.isEmpty()) AccountManager.getInstance().addAccount(name);
                    state.setAccountAddQuery("");
                    state.setAccountAddOpen(false);
                }
            }
            return true;
        } else if (state.isAccountAddOpen()) {
            state.setAccountAddOpen(false);
        }

        float cardStartY = topY + addBtnH + 5.0F;
        float colWidth = (totalWidth - 5) / 2.0F;
        float col1Y = cardStartY, col2Y = cardStartY, cardH = 24.0F;

        String query = state.getSearchQuery().trim().toLowerCase();
        List<String> accounts = AccountManager.getInstance().getSortedAccounts().stream()
                .filter(name -> query.isEmpty() || name.toLowerCase().contains(query))
                .collect(Collectors.toList());

        for (String acc : accounts) {
            boolean isCol1 = col1Y <= col2Y;
            float accX = isCol1 ? startX : startX + colWidth + 5;
            float accY = isCol1 ? col1Y : col2Y;

            if (mouseX >= accX && mouseX <= accX + colWidth && mouseY >= accY && mouseY <= accY + cardH) {
                float starX = accX + colWidth - 38.0F, linkX = accX + colWidth - 25.0F, crossX = accX + colWidth - 13.0F, iconY = accY + 5.0F;

                if (mouseX >= starX && mouseX <= starX + 11.0F && mouseY >= iconY && mouseY <= iconY + 13.0F) {
                    AccountManager.getInstance().toggleFavorite(acc);
                    return true;
                }
                if (mouseX >= linkX && mouseX <= linkX + 11.0F && mouseY >= iconY && mouseY <= iconY + 13.0F) {
                    mc.keyboardHandler.setClipboard(acc);
                    return true;
                }
                if (mouseX >= crossX && mouseX <= crossX + 11.0F && mouseY >= iconY && mouseY <= iconY + 13.0F) {
                    AccountManager.getInstance().removeAccount(acc);
                    return true;
                }

                long now = System.currentTimeMillis();
                if (acc.equals(lastClickedAccount) && (now - lastAccountClickTime) < 400) {
                    if (mc.level != null) AccountManager.getInstance().relogin(acc);
                    else AccountManager.getInstance().setSession(acc);
                    lastAccountClickTime = 0;
                    lastClickedAccount = "";
                } else {
                    lastAccountClickTime = now;
                    lastClickedAccount = acc;
                }
                return true;
            }
            if (isCol1) col1Y += cardH + 4.0F;
            else col2Y += cardH + 4.0F;
        }
        return false;
    }
}