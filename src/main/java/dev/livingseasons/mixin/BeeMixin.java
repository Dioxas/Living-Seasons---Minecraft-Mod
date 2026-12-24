package dev.livingseasons.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.livingseasons.world.Animals;
import net.minecraft.world.entity.animal.bee.Bee;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Bees fly home when it gets cold, the way they do for rain and night. */
@Mixin(Bee.class)
public class BeeMixin {
	@ModifyExpressionValue(method = "wantsToEnterHive", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/animal/bee/Bee;isTiredOfLookingForNectar()Z"))
	private boolean livingSeasons$goHome(boolean tired) {
		Bee self = (Bee) (Object) this;
		return tired || Animals.beesStayHome(self.level(), self.blockPosition());
	}
}
