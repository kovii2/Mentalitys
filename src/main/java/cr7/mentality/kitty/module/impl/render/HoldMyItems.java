package cr7.mentality.kitty.module.impl.render;

import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.repository.PackRepository;
import cr7.mentality.Client;
import cr7.mentality.auxiliary.client.persiki.HoldMyItemsCompat;
import cr7.mentality.enjoy.event.EventManager;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.MinecraftStartEvent;
import cr7.mentality.enjoy.event.list.ResourceReloadEvent;
import cr7.mentality.kitty.display.mainmenu.PanelRefractions;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;


public final class HoldMyItems extends Module {
    private static final String RESOURCE_PACK_ID = "holdmyitems:pack_test";
    private static final ReloadCompletionListener RELOAD_COMPLETION = new ReloadCompletionListener();

    public HoldMyItems() {
        super("HoldMyItems", "Скачайте мод сам е сче", Category.RENDER);sub("Cosmetic");
    }

    public static boolean isActive() {
        return Client.INSTANCE.moduleManager.getEnabled(HoldMyItems.class) != null;
    }

    @Override
    protected void onEnable() {
        HoldMyItemsCompat.updateHmiState(true);
        syncResourcePack(true);
    }

    @Override
    protected void onDisable() {
        HoldMyItemsCompat.updateHmiState(false);
        syncResourcePack(false);
    }

    @EventTarget
    public void onClientStart(MinecraftStartEvent event) {
        if (isActive()) {
            syncResourcePack(true);
        }
    }

    private static void syncResourcePack(boolean enabled) {
        if (mc == null) {
            return;
        }

        mc.execute(() -> {
            PackRepository repository = mc.getResourcePackRepository();
            repository.reload();
            boolean selected = repository.getSelectedIds().contains(RESOURCE_PACK_ID);
            boolean changed = enabled
                    ? !selected && repository.addPack(RESOURCE_PACK_ID)
                    : selected && repository.removePack(RESOURCE_PACK_ID);
            if (changed) {
                boolean restoreMenu = PanelRefractions.suspendForReload(mc);
                if (restoreMenu) {
                    RELOAD_COMPLETION.arm();
                }
                try {
                    mc.options.updateResourcePacks(repository);
                } catch (RuntimeException exception) {
                    if (restoreMenu) {
                        RELOAD_COMPLETION.complete(mc);
                    }
                    throw exception;
                }
            }
        });
    }

    private static final class ReloadCompletionListener {
        private boolean armed;

        private void arm() {
            if (this.armed) {
                return;
            }
            this.armed = true;
            EventManager.register(this);
        }

        private void complete(Minecraft client) {
            if (!this.armed) {
                return;
            }
            this.armed = false;
            EventManager.unregister(this);
        }

        @EventTarget
        public void onResourceReload(ResourceReloadEvent event) {
            complete(event.getClient());
        }
    }
}