package com.evandev.reliable_replacer.util;

import com.evandev.reliable_replacer.data.ItemReplacement;
import com.evandev.reliable_replacer.logic.RuleManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
//? if <1.21.2 {
/*import net.minecraft.nbt.Tag;
*///?}
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.Clearable;
//? if >=1.21 {
import net.minecraft.world.RandomizableContainer;
//?} else {
/*import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
*///?}
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

public class BlockUtil {

    public static void processChunkBlocks(ChunkAccess chunk, Map<Block, ?> rules, BiConsumer<BlockPos, BlockState> action) {
        if (rules.isEmpty()) return;
        BlockPos.MutableBlockPos mutablePos = new BlockPos.MutableBlockPos();
        int chunkStartX = chunk.getPos().getMinBlockX();
        int chunkStartZ = chunk.getPos().getMinBlockZ();

        LevelChunkSection[] sections = chunk.getSections();
        boolean processAir = false;
        for (Block block : rules.keySet()) {
            if (block.defaultBlockState().isAir()) {
                processAir = true;
                break;
            }
        }
        Predicate<BlockState> hasRule = state -> rules.containsKey(state.getBlock());

        for (int i = 0; i < sections.length; i++) {
            LevelChunkSection section = sections[i];
            if (section == null || (section.hasOnlyAir() && !processAir)) continue;
            if (!section.maybeHas(hasRule)) continue;

            int bottomY = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(i));

            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        BlockState original = section.getBlockState(x, y, z);
                        if (!rules.containsKey(original.getBlock())) continue;

                        mutablePos.set(chunkStartX + x, bottomY + y, chunkStartZ + z);
                        action.accept(mutablePos, original);
                    }
                }
            }
        }
    }

    public static void applyItemReplacements(CompoundTag blockEntityNbt, List<ItemReplacement> replacements) {
        if (replacements == null || replacements.isEmpty() || blockEntityNbt == null) return;

        for (ItemReplacement replacement : replacements) {
            String[] path = replacement.list_name.split("\\.");
            CompoundTag currentTag = blockEntityNbt;

            for (int i = 0; i < path.length - 1; i++) {
                //? if <1.21.2 {
                /*CompoundTag next = currentTag.contains(path[i], Tag.TAG_COMPOUND) ? currentTag.getCompound(path[i]) : null;
                *///?} else {
                CompoundTag next = currentTag.getCompound(path[i]).orElse(null);
                //?}
                if (next != null) {
                    currentTag = next;
                } else {
                    currentTag = null;
                    break;
                }
            }

            if (currentTag == null) continue;

            String targetKey = path[path.length - 1];

            //? if <1.21.2 {
            /*if (currentTag.contains(targetKey, Tag.TAG_LIST)) {
                ListTag listTag = currentTag.getList(targetKey, Tag.TAG_COMPOUND);
                for (int i = 0; i < listTag.size(); i++) {
                    CompoundTag itemTag = listTag.getCompound(i);
                    replaceItemInTag(itemTag, replacement);
                }
            } else if (currentTag.contains(targetKey, Tag.TAG_COMPOUND)) {
                CompoundTag itemTag = currentTag.getCompound(targetKey);
                replaceItemInTag(itemTag, replacement);
            }
            *///?} else {
            Optional<ListTag> listTag = currentTag.getList(targetKey);
            if (listTag.isPresent()) {
                for (int i = 0; i < listTag.get().size(); i++) {
                    listTag.get().getCompound(i).ifPresent(itemTag -> replaceItemInTag(itemTag, replacement));
                }
            } else {
                currentTag.getCompound(targetKey).ifPresent(itemTag -> replaceItemInTag(itemTag, replacement));
            }
            //?}
        }
    }

    private static void replaceItemInTag(CompoundTag itemTag, ItemReplacement replacement) {
        //? if <1.21.2 {
        /*String itemId = itemTag.getString("id");
        *///?} else {
        String itemId = itemTag.getStringOr("id", "");
        //?}
        if (replacement.matchPattern != null && replacement.matchPattern.matcher(itemId).matches()) {
            if (replacement.probability != null && ThreadLocalRandom.current().nextFloat() > replacement.probability) {
                return;
            }

            itemTag.putString("id", replacement.replace_id);

            if (replacement.parsedReplaceNbt != null) {
                //? if <1.21.2 {
                /*if (!itemTag.contains("tag", Tag.TAG_COMPOUND)) {
                    itemTag.put("tag", new CompoundTag());
                }
                itemTag.getCompound("tag").merge(replacement.parsedReplaceNbt);
                *///?} else {
                if (itemTag.getCompound("tag").isEmpty()) {
                    itemTag.put("tag", new CompoundTag());
                }
                itemTag.getCompoundOrEmpty("tag").merge(replacement.parsedReplaceNbt);
                //?}
            }
        }
    }

    public static boolean swapBlockWithNbt(Level level, BlockPos pos, BlockState replacement, boolean keepNbt, CompoundTag customNbt, List<ItemReplacement> itemReplacements, int flags) {
        BlockState currentState = level.getBlockState(pos);
        boolean stateChanged = !currentState.equals(replacement);
        CompoundTag nbtData = null;

        BlockEntity be = level.getBlockEntity(pos);
        if (keepNbt && be != null) {
            nbtData = CompatUtil.saveBlockEntity(be, level.registryAccess());
            if (stateChanged) {
                clearForSwap(be);
            }
        }

        boolean success;
        if (!stateChanged) {
            success = true;
        } else {
            success = level.setBlock(pos, replacement, flags);
        }

        if (success && (nbtData != null || customNbt != null || (itemReplacements != null && !itemReplacements.isEmpty()))) {
            BlockEntity newBlockEntity = level.getBlockEntity(pos);
            if (newBlockEntity != null) {
                CompoundTag finalNbt = CompatUtil.saveBlockEntity(newBlockEntity, level.registryAccess());

                if (nbtData != null) {
                    nbtData.remove("id");
                    nbtData.remove("x");
                    nbtData.remove("y");
                    nbtData.remove("z");
                    finalNbt.merge(nbtData);
                }

                if (customNbt != null) {
                    CompoundTag customCopy = customNbt.copy();
                    customCopy.remove("id");
                    customCopy.remove("x");
                    customCopy.remove("y");
                    customCopy.remove("z");
                    finalNbt.merge(customCopy);
                }

                applyItemReplacements(finalNbt, itemReplacements);

                CompatUtil.loadBlockEntity(newBlockEntity, finalNbt, level.registryAccess());
                newBlockEntity.setChanged();

                level.sendBlockUpdated(pos, currentState, replacement, flags);
            }
        }
        return success;
    }

    private static void clearForSwap(BlockEntity be) {
        //? if >=1.21 {
        if (be instanceof RandomizableContainer randomizable) randomizable.setLootTable(null);
        //?} else {
        /*if (be instanceof RandomizableContainerBlockEntity randomizable) randomizable.setLootTable(null, 0L);
        *///?}
        if (be instanceof Clearable clearable) clearable.clearContent();
    }

    public static void safeSetBlock(LevelAccessor level, ChunkAccess currentChunk, BlockPos pos, BlockState state, boolean keepNbt, CompoundTag customNbt, List<ItemReplacement> itemReplacements) {
        int cx = pos.getX() >> 4;
        int cz = pos.getZ() >> 4;
        BlockState currentState = currentChunk.getBlockState(pos);
        boolean stateChanged = !currentState.equals(state);

        CompoundTag nbtData = null;
        if (keepNbt) {
            BlockEntity oldBe = currentChunk.getBlockEntity(pos);
            if (oldBe != null) {
                nbtData = CompatUtil.saveBlockEntity(oldBe, level.registryAccess());
                if (stateChanged) {
                    clearForSwap(oldBe);
                }
            } else {
                CompoundTag deferredNbt = CompatUtil.blockEntityNbtForSaving(currentChunk, pos, level.registryAccess());
                if (deferredNbt != null) {
                    nbtData = deferredNbt.copy();
                }
            }
        }

        if (cx == CompatUtil.chunkX(currentChunk.getPos()) && cz == CompatUtil.chunkZ(currentChunk.getPos())) {
            if (stateChanged) {
                currentChunk.removeBlockEntity(pos);

                //? if <1.21.2 {
                /*currentChunk.setBlockState(pos, state, false);
                *///?} else {
                currentChunk.setBlockState(pos, state);
                //?}

                CompatUtil.updatePoi(level, pos, currentState, state);

                if (state.hasBlockEntity() && state.getBlock() instanceof EntityBlock entityBlock) {
                    BlockEntity newBe = entityBlock.newBlockEntity(pos, state);
                    if (newBe != null) {
                        currentChunk.setBlockEntity(newBe);
                    }
                }
            }

            if (nbtData != null || customNbt != null || (itemReplacements != null && !itemReplacements.isEmpty())) {
                BlockEntity be = currentChunk.getBlockEntity(pos);
                CompoundTag finalNbt = new CompoundTag();
                if (be != null) {
                    finalNbt = CompatUtil.saveBlockEntity(be, level.registryAccess());
                }

                if (nbtData != null) {
                    nbtData.remove("id");
                    nbtData.remove("x");
                    nbtData.remove("y");
                    nbtData.remove("z");
                    finalNbt.merge(nbtData);
                }

                if (customNbt != null) {
                    CompoundTag copy = customNbt.copy();
                    copy.putInt("x", pos.getX());
                    copy.putInt("y", pos.getY());
                    copy.putInt("z", pos.getZ());
                    copy.remove("id");
                    finalNbt.merge(copy);
                }

                applyItemReplacements(finalNbt, itemReplacements);

                if (be != null) {
                    CompatUtil.loadBlockEntity(be, finalNbt, level.registryAccess());
                } else if (state.hasBlockEntity() || state.getBlock() instanceof EntityBlock) {
                    if (finalNbt.contains("id")) {
                        currentChunk.setBlockEntityNbt(finalNbt);
                    }
                }
            }
        } else {
            try {
                if (level instanceof ServerLevel sl && !sl.isLoaded(pos)) return;
                if (level instanceof WorldGenRegion wgr && !wgr.hasChunk(cx, cz)) return;

                if (stateChanged) {
                    level.setBlock(pos, state, 50);
                }
                if (nbtData != null || customNbt != null || (itemReplacements != null && !itemReplacements.isEmpty())) {
                    BlockEntity be = level.getBlockEntity(pos);
                    if (be != null) {
                        CompoundTag finalNbt = CompatUtil.saveBlockEntity(be, level.registryAccess());
                        if (nbtData != null) {
                            nbtData.remove("id");
                            nbtData.remove("x");
                            nbtData.remove("y");
                            nbtData.remove("z");
                            finalNbt.merge(nbtData);
                        }
                        if (customNbt != null) {
                            CompoundTag copy = customNbt.copy();
                            copy.remove("id");
                            copy.remove("x");
                            copy.remove("y");
                            copy.remove("z");
                            finalNbt.merge(copy);
                        }
                        applyItemReplacements(finalNbt, itemReplacements);
                        CompatUtil.loadBlockEntity(be, finalNbt, level.registryAccess());
                    }
                }
            } catch (Exception ignored) {
            }
        }
    }
}