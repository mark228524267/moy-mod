package com.arcanum.mixin;

import com.arcanum.client.CutsceneClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Во время катсцены каста камера плавно облетает героя вокруг (облёт, наезд на кульминации). */
@Mixin(Camera.class)
public abstract class CameraMixin {
	@Shadow protected abstract void setRotation(float yaw, float pitch);

	@Shadow protected abstract void setPos(double x, double y, double z);

	@Inject(method = "update", at = @At("TAIL"))
	private void arcanum$orbit(CallbackInfo ci) {
		if (!CutsceneClient.active()) return;
		MinecraftClient mc = MinecraftClient.getInstance();
		Entity p = mc.player;
		if (p == null || mc.world == null) return;
		float delta = mc.getRenderTickCounter().getTickDelta(false);
		double prog = CutsceneClient.progress(delta);
		Vec3d center = p.getLerpedPos(delta).add(0, p.getHeight() * 0.62, 0);
		double a = Math.toRadians(CutsceneClient.baseYaw()) + Math.PI * (0.25 + 1.5 * prog) - 0.3;
		double pull = Math.max(0.0, (prog - 0.62) / 0.38);
		double dist = 3.0 + 1.2 * Math.sin(prog * Math.PI) + 3.5 * pull * pull;
		double rise = 0.2 + 1.1 * Math.sin(prog * Math.PI) + 1.5 * pull;
		Vec3d want = center.add(-Math.sin(a) * dist, rise, Math.cos(a) * dist);
		// не пускаем камеру в стену: укорачиваем луч от героя до камеры
		BlockHitResult hit = mc.world.raycast(new RaycastContext(center, want, RaycastContext.ShapeType.VISUAL, RaycastContext.FluidHandling.NONE, p));
		Vec3d pos = hit.getType() == HitResult.Type.MISS ? want : center.add(hit.getPos().subtract(center).multiply(0.92));
		double dx = center.x - pos.x, dy = center.y - pos.y, dz = center.z - pos.z;
		double horiz = Math.sqrt(dx * dx + dz * dz);
		float yaw = (float) (Math.atan2(-dx, dz) * 180.0 / Math.PI);
		float pitch = (float) (-(Math.atan2(dy, horiz) * 180.0 / Math.PI));
		setPos(pos.x, pos.y, pos.z);
		setRotation(yaw, pitch);
	}
}
