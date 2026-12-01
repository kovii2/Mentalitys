package cr7.mentality.kitty.display.mainmenu;

import lombok.Getter;
import lombok.Setter;
import cr7.mentality.kitty.display.mainmenu.popup.Modal;
import cr7.mentality.kitty.display.mainmenu.popup.ModuleSettingsModal;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.auxiliary.math.Animation;
import cr7.mentality.auxiliary.render.renders.font.Fonts;

import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

@Getter
@Setter
public final class PanelLapState {
    public enum Tab { CATEGORY, COSMETICS, ACCOUNTS, SETTINGS, AUTOBUY }

    private final Animation openAnimation = new Animation(0.0F, 0.16F);
    private final Animation categoryAnim = new Animation(1.0F, 0.35F);
    private final Animation searchWidthAnim = new Animation(0.0F, 0.18F);
    private final Animation descAnim = new Animation(0.0F, 0.16F);
    private final Animation accountAddAnim = new Animation(0.0F, 0.22F);
    private final Animation holdAnim = new Animation(0.0F, 0.18F);

    private boolean open;
    private boolean closing;
    private boolean holdActive;

    private Tab currentTab = Tab.CATEGORY;
    private Category currentCategory = Category.COMBAT;
    private Category targetCategory = Category.COMBAT;
    private int categoryDirection = 1;

    private boolean searchFocused;
    private String searchQuery = "";

    private boolean accountAddOpen;
    private String accountAddQuery = "";

    private Module hoveredModule;
    private String lastDescription = "";

    private final List<Modal> modalStack = new CopyOnWriteArrayList<>();
    private final Map<String, Animation> subCategoryAnimations = new HashMap<>();
    private final Set<String> collapsedSubCategories = new HashSet<>();

    private float panelX = 140;
    private float panelY = 90;
    private float panelWidth = 410;
    private float panelHeight = 255;
    private boolean positionInitialized;

    private float scrollOffset = 0.0F;
    private float targetScroll = 0.0F;
    private float maxScroll = 0.0F;

    public boolean isSubCategoryCollapsed(String name) {
        return collapsedSubCategories.contains(name.toLowerCase());
    }

    public Animation getSubCategoryAnim(String name) {
        String key = name.toLowerCase();
        return subCategoryAnimations.computeIfAbsent(key, k -> {
            float initial = isSubCategoryCollapsed(k) ? 0.0F : 1.0F;
            Animation a = new Animation(initial, 0.24F);
            a.setValue(initial);
            return a;
        });
    }

    public void toggleSubCategory(String name) {
        String key = name.toLowerCase();
        if (collapsedSubCategories.contains(key)) {
            collapsedSubCategories.remove(key);
        } else {
            collapsedSubCategories.add(key);
        }
        Animation anim = getSubCategoryAnim(key);
        anim.setTarget(isSubCategoryCollapsed(key) ? 0.0F : 1.0F);
    }

    public Modal getActiveModal() {
        if (modalStack.isEmpty()) return null;
        if (modalStack.size() == 1) return modalStack.get(0);
        return new CompositeModal(modalStack);
    }

    public void openModal(Modal modal) {
        if (modal == null) return;
        if (modal instanceof ModuleSettingsModal) {
            modalStack.removeIf(m -> m instanceof ModuleSettingsModal);
        }
        if (!modalStack.contains(modal)) {
            modalStack.add(modal);
        }
    }

    public void setActiveModal(Modal modal) {
        if (modal == null) {
            closeTopmostModal();
        } else {
            openModal(modal);
        }
    }

    public void closeTopmostModal() {
        if (!modalStack.isEmpty()) {
            modalStack.remove(modalStack.size() - 1);
        }
    }

    public void update() {
        modalStack.removeIf(Modal::isFinished);

        for (Animation anim : subCategoryAnimations.values()) {
            anim.update();
        }

        openAnimation.setTarget(open && !closing ? 1.0F : 0.0F);
        openAnimation.update();

        holdAnim.setTarget(holdActive ? 1.0F : 0.0F);
        holdAnim.update();

        if (closing && openAnimation.getValue() <= 0.01F) {
            open = false;
            closing = false;
            holdActive = false;
            holdAnim.setValue(0.0F);
            searchFocused = false;
            accountAddOpen = false;
            accountAddQuery = "";
            hoveredModule = null;
            modalStack.clear();
            resetScroll();
        }

        categoryAnim.update();

        float targetW = 0.0F;
        float textWidth = Fonts.SF_MEDIUM.getWidth(searchQuery, 8.5F);
        if (searchFocused) {
            targetW = Math.max(105.0F, textWidth + 34.0F);
        } else if (!searchQuery.isEmpty()) {
            targetW = textWidth + 30.0F;
        }

        searchWidthAnim.setTarget(targetW);
        searchWidthAnim.update();

        accountAddAnim.setTarget(accountAddOpen ? 1.0F : 0.0F);
        accountAddAnim.update();

        boolean showDesc = hoveredModule != null && hoveredModule.hasDescription() && !holdActive;
        if (showDesc) {
            lastDescription = hoveredModule.getDescription();
        }
        descAnim.setTarget(showDesc ? 1.0F : 0.0F);
        descAnim.update();

        targetScroll = Math.max(0.0F, Math.min(targetScroll, maxScroll));
        scrollOffset += (targetScroll - scrollOffset) * 0.18F;
        if (Math.abs(targetScroll - scrollOffset) < 0.1F) {
            scrollOffset = targetScroll;
        }
    }

    public void scroll(float delta) {
        this.targetScroll -= delta;
        this.targetScroll = Math.max(0.0F, Math.min(this.targetScroll, maxScroll));
    }

    public void resetScroll() {
        this.scrollOffset = 0.0F;
        this.targetScroll = 0.0F;
    }

    public void switchCategory(Category cat) {
        this.currentTab = Tab.CATEGORY;
        if (this.currentCategory == cat) return;
        this.categoryDirection = cat.ordinal() >= currentCategory.ordinal() ? 1 : -1;
        this.currentCategory = cat;
        this.targetCategory = cat;
        this.categoryAnim.setValue(0.7F);
        this.categoryAnim.setTarget(1.0F);
        this.accountAddOpen = false;
        resetScroll();
    }

    public void openCosmeticsTab() {
        if (this.currentTab != Tab.COSMETICS) {
            this.currentTab = Tab.COSMETICS;
            this.categoryDirection = 1;
            this.categoryAnim.setValue(0.7F);
            this.categoryAnim.setTarget(1.0F);
            this.accountAddOpen = false;
            resetScroll();
        }
    }

    public void openAccountsTab() {
        if (this.currentTab != Tab.ACCOUNTS) {
            this.currentTab = Tab.ACCOUNTS;
            this.categoryDirection = 1;
            this.categoryAnim.setValue(0.7F);
            this.categoryAnim.setTarget(1.0F);
            this.accountAddOpen = false;
            resetScroll();
        }
    }

    public void openSettingsTab() {
        if (this.currentTab != Tab.SETTINGS) {
            this.currentTab = Tab.SETTINGS;
            this.categoryDirection = 1;
            this.categoryAnim.setValue(0.7F);
            this.categoryAnim.setTarget(1.0F);
            this.accountAddOpen = false;
            resetScroll();
        }
    }

    public void openAutoBuyTab() {
        if (this.currentTab != Tab.AUTOBUY) {
            this.currentTab = Tab.AUTOBUY;
            this.categoryDirection = 1;
            this.categoryAnim.setValue(0.7F);
            this.categoryAnim.setTarget(1.0F);
            this.accountAddOpen = false;
            resetScroll();
        }
    }

    public void suspend() {
        this.open = false;
        this.closing = false;
    }

    public void open() {
        this.open = true;
        this.closing = false;
        this.openAnimation.setTarget(1.0F);
    }

    public void beginClose() {
        if (!this.open || this.closing) return;
        this.closing = true;
        this.openAnimation.setTarget(0.0F);
        this.accountAddOpen = false;
        this.hoveredModule = null;
        this.modalStack.clear();
    }

    public boolean isInteractive() {
        return this.open && !this.closing;
    }

    private static class CompositeModal implements Modal {
        private final List<Modal> stack;

        CompositeModal(List<Modal> stack) {
            this.stack = stack;
        }

        @Override
        public void render(int mouseX, int mouseY, float screenWidth, float screenHeight, float alpha) {
            for (Modal modal : stack) {
                modal.render(mouseX, mouseY, screenWidth, screenHeight, alpha);
            }
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            for (int i = stack.size() - 1; i >= 0; i--) {
                Modal modal = stack.get(i);
                if (modal.mouseClicked(mouseX, mouseY, button)) {
                    return true;
                }
            }
            return false;
        }

        @Override
        public void mouseReleased(double mouseX, double mouseY, int button) {
            for (int i = stack.size() - 1; i >= 0; i--) {
                stack.get(i).mouseReleased(mouseX, mouseY, button);
            }
        }

        @Override
        public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
            if (!stack.isEmpty()) {
                return stack.get(stack.size() - 1).keyPressed(keyCode, scanCode, modifiers);
            }
            return false;
        }

        @Override
        public void charTyped(int codePoint) {
            if (!stack.isEmpty()) {
                stack.get(stack.size() - 1).charTyped(codePoint);
            }
        }

        @Override
        public boolean isFinished() {
            return stack.isEmpty();
        }

        @Override
        public void handleScroll(double deltaY) {
            if (!stack.isEmpty()) {
                stack.get(stack.size() - 1).handleScroll(deltaY);
            }
        }

        @Override
        public boolean isTyping() {
            for (int i = stack.size() - 1; i >= 0; i--) {
                if (stack.get(i).isTyping()) return true;
            }
            return false;
        }
    }
}