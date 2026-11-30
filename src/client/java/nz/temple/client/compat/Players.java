package nz.temple.client.compat;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;

public final class Players {
	private Players() {
	}

	public static void swing(LivingEntity entity, InteractionHand hand) {
		//? if >=26.3 {
		/*entity.swing(hand, entity.getItemInHand(hand).getAttackAnimation(), false);
		*///?} else {
		entity.swing(hand);
		//?}
	}

	public static void swingLocal(LocalPlayer player, InteractionHand hand) {
		//? if >=26.3 {
		/*player.swing(hand, player.getItemInHand(hand).getAttackAnimation(), false);
		*///?} else {
		player.swing(hand, false);
		//?}
	}

	public static void swingPacket(LocalPlayer player, InteractionHand hand) {
		//? if >=26.3 {
		/*player.connection.send(net.minecraft.network.protocol.game.ServerboundPunchPacket.INSTANCE);
		*///?} else {
		player.connection.send(new net.minecraft.network.protocol.game.ServerboundSwingPacket(hand));
		//?}
	}

	public static void message(net.minecraft.world.entity.player.Player player, net.minecraft.network.chat.Component text) {
		//? if >=26 {
		player.sendSystemMessage(text);
		//?} else {
		/*player.displayClientMessage(text, false);
		*///?}
	}

	public static boolean isSwinging(LivingEntity entity) {
		//? if >=26.3 {
		/*return entity.isSwinging();
		*///?} else {
		return entity.swinging;
		//?}
	}

	public static float swingProgress(LivingEntity entity, float partialTick) {
		//? if >=26.3 {
		/*return entity.getSwingAnimation(partialTick);
		*///?} else {
		return entity.getAttackAnim(partialTick);
		//?}
	}
}
