import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import io.netty.buffer.Unpooled;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import net.fabricmc.fabric.impl.recipe.sync.ClientboundRecipeSyncPayload;
import net.fabricmc.fabric.impl.recipe.sync.RecipeSyncImpl;
import net.minecraft.SharedConstants;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SuspiciousStewEffects;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapelessRecipe;

/**
 * Run ./gradlew -I repro/recipe.gradle checkRecipeWire on ViaFabricPlus ver/26.4 (JDK 25).
 * The synthetic payloads below come from encode() running with MC 26.2
 * and Fabric API 0.154.0+26.2. Running this same class on that classpath checks them.
 * No network connection, server, JEI or Minecraft client is started by the probe.
 */
public final class RecipeWire {
    private static final String BUTTON_262 =
            "011c6d696e6563726166743a6372616674696e675f73686170656c657373010d73616d706c653a627574746f6e0103008906010000010201";
    private static final String STEW_PREFIX =
            "011c6d696e6563726166743a6372616674696e675f73686170656c657373010b73616d706c653a73746577010300db0a01010035010b3c0102";

    private static ShapelessRecipe recipe(Item input) {
        var effects = new SuspiciousStewEffects(List.of(new SuspiciousStewEffects.Entry(MobEffects.FIRE_RESISTANCE, 60)));
        var patch = DataComponentPatch.builder().set(DataComponents.SUSPICIOUS_STEW_EFFECTS, effects).build();
        var result = input != Items.STONE ? new ItemStackTemplate(Items.SUSPICIOUS_STEW, patch) : new ItemStackTemplate(Items.STONE_BUTTON);
        return new ShapelessRecipe(new Recipe.CommonInfo(true),
                new CraftingRecipe.CraftingBookInfo(CraftingBookCategory.MISC, ""),
                result, List.of(Ingredient.of(input)));
    }

    private static byte[] encode(RegistryAccess registry, ShapelessRecipe recipe, String name) {
        var key = ResourceKey.create(Registries.RECIPE, Identifier.parse("sample:" + name));
        var entry = new ClientboundRecipeSyncPayload.Entry(recipe.getSerializer(), List.of(new RecipeHolder<>(key, recipe)));
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), registry);
        try {
            ClientboundRecipeSyncPayload.CODEC.encode(buf, new ClientboundRecipeSyncPayload(List.of(entry)));
            var payload = new byte[buf.readableBytes()];
            buf.readBytes(payload);
            return payload;
        } finally {
            buf.release();
        }
    }

    private static ShapelessRecipe decode(RegistryAccess registry, byte[] payload) {
        var buf = new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(payload), registry);
        try {
            var packet = ClientboundRecipeSyncPayload.CODEC.decode(buf);
            if (buf.isReadable() || packet.entries().size() != 1 || packet.entries().getFirst().recipes().size() != 1) {
                throw new AssertionError("Expected exactly one recipe with no unread bytes");
            }
            return (ShapelessRecipe) packet.entries().getFirst().recipes().getFirst().value();
        } finally {
            buf.release();
        }
    }

    @SuppressWarnings("unchecked")
    private static JsonElement json(RegistryAccess registry, ShapelessRecipe recipe) {
        var codec = (MapCodec<ShapelessRecipe>) (MapCodec<?>) recipe.getSerializer().codec();
        return codec.codec().encodeStart(registry.createSerializationContext(JsonOps.INSTANCE), recipe).getOrThrow();
    }

    public static void main(String[] args) {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var version = SharedConstants.getCurrentVersion().name();
        if (!version.equals("26.2") && !version.equals("26.4.1")) throw new IllegalArgumentException(version);
        var registry = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        RecipeSyncImpl.addSynchronizedSerializer(recipe(Items.STONE).getSerializer());
        var components = BuiltInRegistries.DATA_COMPONENT_TYPE;
        var items = BuiltInRegistries.ITEM;
        System.out.println(version + " component 53=" + components.getKey(components.byIdOrThrow(53))
                + ", item 777=" + items.getKey(items.byIdOrThrow(777))
                + ", bowl=" + items.getId(Items.BOWL) + ", iron=" + items.getId(Items.IRON_INGOT));

        // Only the ingredient's final VarInt changes between the two stew payloads.
        record Case(String name, Item ingredient, String hex, int oldIngredientId) {}
        var cases = List.of(new Case("button", Items.STONE, BUTTON_262, 1),
                new Case("stew", Items.BOWL, STEW_PREFIX + "9807", 920),
                new Case("stew", Items.IRON_INGOT, STEW_PREFIX + "a407", 932));
        for (var test : cases) {
            var input = recipe(test.ingredient());
            var current = encode(registry, input, test.name());
            var reference = HexFormat.of().parseHex(test.hex());
            var label = test.name() + " with " + items.getKey(test.ingredient());
            if (!json(registry, input).equals(json(registry, decode(registry, current)))) {
                throw new AssertionError("Same-version round trip failed for " + label);
            }
            System.out.println(version + " round trip passed for " + label);
            if (version.equals("26.2")) {
                if (items.getId(test.ingredient()) != test.oldIngredientId() || !Arrays.equals(reference, current)) {
                    throw new AssertionError("Fixture drift for " + label);
                }
            } else if (test.name().equals("stew")) {
                try {
                    decode(registry, reference);
                    throw new AssertionError("Unexpected success reading " + label);
                } catch (IllegalArgumentException ex) {
                    boolean inPatch = Arrays.stream(ex.getStackTrace()).anyMatch(frame ->
                            frame.getClassName().startsWith("net.minecraft.core.component.DataComponentPatch$"));
                    if (!inPatch || !("No value with id " + test.oldIngredientId()).equals(ex.getMessage())) throw ex;
                    System.out.println("26.2 " + label + " -> " + ex.getMessage());
                }
            } else {
                var decoded = json(registry, decode(registry, reference)).getAsJsonObject();
                var item = decoded.getAsJsonObject("result").get("id").getAsString();
                if (!item.equals("minecraft:dried_ghast")) throw new AssertionError(decoded);
                System.out.println("26.2 stone button -> " + item + " (no bytes left over)");
            }
        }
    }
}
