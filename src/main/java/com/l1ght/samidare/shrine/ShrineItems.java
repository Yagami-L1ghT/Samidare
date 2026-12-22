package com.l1ght.samidare.shrine;

import com.l1ght.samidare.registry.ShrineContent;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

public final class ShrineItems {
    public static final int WISH_LIMIT = 160;
    public static final int AUTHOR_LIMIT = 32;

    public record Wish(UUID owner, String author, String text) {
        public static final Codec<Wish> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("owner").forGetter(Wish::owner),
                Codec.string(1, AUTHOR_LIMIT).fieldOf("author").forGetter(Wish::author),
                Codec.string(1, WISH_LIMIT).fieldOf("text").forGetter(Wish::text)
        ).apply(instance, Wish::new));
        public static final StreamCodec<RegistryFriendlyByteBuf, Wish> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Wish::owner, ByteBufCodecs.stringUtf8(AUTHOR_LIMIT), Wish::author,
                ByteBufCodecs.stringUtf8(WISH_LIMIT), Wish::text, Wish::new);
    }

    public static final class Ema extends Item {
        public Ema() {
            super(com.l1ght.samidare.port.RegistryKeys.item().stacksTo(1));
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (player instanceof ServerPlayer serverPlayer) ShrinePackets.editHeld(serverPlayer, hand);
            return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay display, java.util.function.Consumer<Component> lines, TooltipFlag flag) {
            Wish wish = stack.get(ShrineContent.WISH.get());
            lines.accept(Component.translatable(wish == null ? "tooltip.samidare.ema.blank" : "tooltip.samidare.ema.written")
                    .withStyle(ChatFormatting.GRAY));
        }
    }

    public enum Grade {
        GREAT_BLESSING("great_blessing", 12), MIDDLE_BLESSING("middle_blessing", 25), SMALL_BLESSING("small_blessing", 30),
        SMALL_CURSE("small_curse", 19), MIDDLE_CURSE("middle_curse", 10), GREAT_CURSE("great_curse", 4);

        private final String name;
        private final int weight;

        Grade(String name, int weight) {
            this.name = name;
            this.weight = weight;
        }

        public String id() { return "shrine_omikuji_" + name; }

        public static Grade draw(RandomSource random) {
            int choice = random.nextInt(100);
            for (Grade grade : values()) {
                choice -= grade.weight;
                if (choice < 0) return grade;
            }
            throw new IllegalStateException("Omikuji weights must add up to 100");
        }

        public ItemStack stack() {
            return com.l1ght.samidare.registry.SamidareContent.ITEMS_BY_ID.get(id()).get().getDefaultInstance();
        }

        public Component message() {
            return Component.translatable("tooltip.samidare." + id());
        }
    }

    public static final class Omikuji extends Item {
        private final Grade grade;

        public Omikuji(Grade grade) {
            super(com.l1ght.samidare.port.RegistryKeys.item());
            this.grade = grade;
        }

        Grade grade() { return grade; }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (!level.isClientSide()) ShrinePackets.readFortune((ServerPlayer) player, grade);
            return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay display, java.util.function.Consumer<Component> lines, TooltipFlag flag) {
            lines.accept(grade.message().copy().withStyle(ChatFormatting.GRAY));
            lines.accept(Component.translatable("tooltip.samidare.shrine.fortune_item").withStyle(ChatFormatting.GRAY));
        }
    }

    private ShrineItems() {}
}
