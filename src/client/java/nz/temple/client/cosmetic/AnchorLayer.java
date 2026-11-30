package nz.temple.client.cosmetic;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.joml.Matrix4f;

public final class AnchorLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
	private final ModelPart[] parts = new ModelPart[6];
	private final Matrix4f[] out = {new Matrix4f(), new Matrix4f(), new Matrix4f(), new Matrix4f(), new Matrix4f(), new Matrix4f()};

	public AnchorLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
		super(parent);
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
		if (!Anchor.wanted()) {
			return;
		}
		PlayerModel model = getParentModel();
		parts[0] = model.head;
		parts[1] = model.body;
		parts[2] = model.rightArm;
		parts[3] = model.leftArm;
		parts[4] = model.rightLeg;
		parts[5] = model.leftLeg;
		pose.pushPose();
		model.root().translateAndRotate(pose);
		for (int i = 0; i < parts.length; i++) {
			pose.pushPose();
			parts[i].translateAndRotate(pose);
			out[i].set(pose.last().pose());
			pose.popPose();
		}
		pose.popPose();
		Anchor.capture(state.id, out, Minecraft.getInstance().gameRenderer.mainCamera().position());
	}
}
