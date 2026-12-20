package me.mss1r.recruitsrtscommand.mixin;

import com.talhanation.recruits.client.gui.worldmap.WorldMapScreen;
import me.mss1r.recruitsrtscommand.api.WorldMapOverlay;
import me.mss1r.recruitsrtscommand.api.WorldMapOverlayRegistry;
import me.mss1r.recruitsrtscommand.api.WorldMapView;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.talhanation.recruits.client.gui.worldmap.WorldMapScreen")
public abstract class WorldMapScreenMixin {
    @Inject(method = "render", at = @At("TAIL"))
    private void recruitsrtscommand$renderOverlays(GuiGraphics graphics, int mouseX, int mouseY,
                                                   float partialTicks, CallbackInfo ci) {
        WorldMapView view = recruitsrtscommand$view();
        for (WorldMapOverlay overlay : WorldMapOverlayRegistry.overlays()) {
            overlay.renderMap(graphics, mouseX, mouseY, partialTicks, view);
        }
        for (WorldMapOverlay overlay : WorldMapOverlayRegistry.overlays()) {
            overlay.renderUi(graphics, mouseX, mouseY, partialTicks, view);
        }
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void recruitsrtscommand$mouseClicked(double mouseX, double mouseY, int button,
                                                 CallbackInfoReturnable<Boolean> cir) {
        WorldMapView view = recruitsrtscommand$view();
        for (WorldMapOverlay overlay : WorldMapOverlayRegistry.overlays()) {
            if (overlay.mouseClicked(mouseX, mouseY, button, view)) {
                cir.setReturnValue(true);
                return;
            }
        }
    }

    @Inject(method = "mouseReleased", at = @At("HEAD"), cancellable = true)
    private void recruitsrtscommand$mouseReleased(double mouseX, double mouseY, int button,
                                                  CallbackInfoReturnable<Boolean> cir) {
        WorldMapView view = recruitsrtscommand$view();
        for (WorldMapOverlay overlay : WorldMapOverlayRegistry.overlays()) {
            if (overlay.mouseReleased(mouseX, mouseY, button, view)) {
                cir.setReturnValue(true);
                return;
            }
        }
    }

    @Inject(method = "mouseDragged", at = @At("HEAD"), cancellable = true)
    private void recruitsrtscommand$mouseDragged(double mouseX, double mouseY, int button,
                                                 double dragX, double dragY,
                                                 CallbackInfoReturnable<Boolean> cir) {
        WorldMapView view = recruitsrtscommand$view();
        for (WorldMapOverlay overlay : WorldMapOverlayRegistry.overlays()) {
            if (overlay.mouseDragged(mouseX, mouseY, button, dragX, dragY, view)) {
                cir.setReturnValue(true);
                return;
            }
        }
    }

    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
    private void recruitsrtscommand$mouseScrolled(double mouseX, double mouseY,
                                                  //? if >=1.21 {
                                                  /*double scrollX,
                                                  *///?}
                                                  double scrollY,
                                                  CallbackInfoReturnable<Boolean> cir) {
        WorldMapView view = recruitsrtscommand$view();
        for (WorldMapOverlay overlay : WorldMapOverlayRegistry.overlays()) {
            if (overlay.mouseScrolled(mouseX, mouseY, scrollY, view)) {
                cir.setReturnValue(true);
                return;
            }
        }
    }

    @Inject(method = "mouseMoved", at = @At("TAIL"))
    private void recruitsrtscommand$mouseMoved(double mouseX, double mouseY, CallbackInfo ci) {
        WorldMapView view = recruitsrtscommand$view();
        for (WorldMapOverlay overlay : WorldMapOverlayRegistry.overlays()) {
            overlay.mouseMoved(mouseX, mouseY, view);
        }
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void recruitsrtscommand$keyPressed(int keyCode, int scanCode, int modifiers,
                                               CallbackInfoReturnable<Boolean> cir) {
        WorldMapView view = recruitsrtscommand$view();
        for (WorldMapOverlay overlay : WorldMapOverlayRegistry.overlays()) {
            if (overlay.keyPressed(keyCode, scanCode, modifiers, view)) {
                cir.setReturnValue(true);
                return;
            }
        }
    }

    private WorldMapView recruitsrtscommand$view() {
        return new WorldMapView((WorldMapScreen) (Object) this);
    }
}
