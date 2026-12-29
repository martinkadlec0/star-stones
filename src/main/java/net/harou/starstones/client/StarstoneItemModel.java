package net.harou.starstones.client;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4fc;
import org.joml.Vector3fc;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.harou.starstones.StarStones;
import net.harou.starstones.address.Address;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.item.CuboidItemModelWrapper;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.item.ModelRenderProperties;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.client.resources.model.ResolvedModel;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * The Starstone item's model: the plain model, plus the address glyphs when the item stands for a stone a player
 * carries (Carry On draws carried blocks as their item, which doesn't hold the stone's data, and without its owner).
 */
public class StarstoneItemModel implements ItemModel {

	/** The address of the carried stone Carry On is drawing right now, if any; set when Carry On is installed */
	public static Supplier<@Nullable Address> carriedAddress = () -> null;

	private static final Vector3fc[] NO_EXTENTS = new Vector3fc[0];

	private final ItemModel model;
	private final ModelRenderProperties properties;
	private final Matrix4fc transformation;

	private StarstoneItemModel(ItemModel model, ModelRenderProperties properties, Matrix4fc transformation) {
		this.model = model;
		this.properties = properties;
		this.transformation = transformation;
	}

	public static void register() {
		Registry.register(BuiltInClientRegistries.ITEM_MODEL_TYPE, StarStones.asResource("starstone"), Unbaked.MAP_CODEC);
	}

	@Override
	public void update(ItemStackRenderState output, ItemStack item, ItemModelResolver resolver,
		ItemDisplayContext displayContext, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
		model.update(output, item, resolver, displayContext, level, owner, seed);
		// Carry On gives no owner: it tells us whom it draws for
		if (displayContext != ItemDisplayContext.NONE)
			return;
		Address address = carriedAddress.get();
		if (address == null)
			return;
		output.appendModelIdentityElement(address);
		ItemStackRenderState.LayerRenderState layer = output.newLayer();
		layer.setExtents(() -> NO_EXTENTS);
		layer.setLocalTransform(transformation);
		properties.applyToLayer(layer, displayContext);
		layer.setupSpecialModel(Glyphs.INSTANCE, address);
	}

	private enum Glyphs implements SpecialModelRenderer<Address> {
		INSTANCE;

		@Override
		public void submit(@Nullable Address address, PoseStack poseStack, SubmitNodeCollector collector, int lightCoords,
			int overlayCoords, boolean hasFoil, int outlineColor) {
			if (address != null)
				StarstoneRenderer.submitGlyphs(address, poseStack, collector);
		}

		@Override
		public void getExtents(Consumer<Vector3fc> output) {
		}

		@Override
		public @Nullable Address extractArgument(ItemStack stack) {
			return null;
		}
	}

	public record Unbaked(Identifier model) implements ItemModel.Unbaked {
		public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(Identifier.CODEC
			.fieldOf("model")
			.forGetter(Unbaked::model))
			.apply(i, Unbaked::new));

		@Override
		public void resolveDependencies(ResolvableModel.Resolver resolver) {
			resolver.markDependency(model);
		}

		@Override
		public ItemModel bake(BakingContext context, Matrix4fc transformation) {
			ModelBaker baker = context.blockModelBaker();
			ResolvedModel resolved = baker.getModel(model);
			ModelRenderProperties properties = ModelRenderProperties.fromResolvedModel(baker, resolved,
				resolved.getTopTextureSlots());
			ItemModel plain = new CuboidItemModelWrapper.Unbaked(model, Optional.empty(), List.of()).bake(context,
				transformation);
			return new StarstoneItemModel(plain, properties, transformation);
		}

		@Override
		public MapCodec<Unbaked> type() {
			return MAP_CODEC;
		}
	}

}
