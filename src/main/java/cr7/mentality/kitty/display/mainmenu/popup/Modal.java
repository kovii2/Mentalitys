package cr7.mentality.kitty.display.mainmenu.popup;


public interface Modal {
    void render(int mouseX, int mouseY, float screenWidth, float screenHeight, float alpha);
    boolean mouseClicked(double mouseX, double mouseY, int button);
    void mouseReleased(double mouseX, double mouseY, int button);
    boolean keyPressed(int keyCode, int scanCode, int modifiers);
    void charTyped(int codePoint);
    boolean isFinished();
    default void handleScroll(double deltaY) {}
    default boolean isTyping() {
        return false;
    }
}