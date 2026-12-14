package com.evandev.reliable_replacer.data;

import com.evandev.reliable_replacer.Constants;
import com.evandev.reliable_replacer.util.CompatUtil;
import com.google.gson.annotations.JsonAdapter;
import com.google.gson.annotations.SerializedName;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.function.Consumer;
import java.util.regex.Pattern;

public class ReplacementRule {
    @SerializedName(value = "inputs", alternate = {"input"})
    @JsonAdapter(StringOrSetAdapter.class)
    public Set<String> inputs = new HashSet<>();

    public transient String output;

    @SerializedName(value = "outputs", alternate = {"output"})
    @JsonAdapter(StringOrListAdapter.class)
    public List<String> outputs = new ArrayList<>();

    @SerializedName("output_nbt")
    public String outputNbt;

    @SerializedName("input_nbt")
    public String inputNbt;

    @SerializedName("additional_blocks")
    public List<AdditionalBlock> additionalBlocks = new ArrayList<>();

    @SerializedName("item_replacements")
    public List<ItemReplacement> itemReplacements = new ArrayList<>();

    @SerializedName(value = "biomes", alternate = {"biome"})
    @JsonAdapter(StringOrSetAdapter.class)
    public Set<String> biomes = new HashSet<>();

    @SerializedName(value = "dimensions", alternate = {"dimension"})
    @JsonAdapter(StringOrSetAdapter.class)
    public Set<String> dimensions = new HashSet<>();

    @SerializedName(value = "structures", alternate = {"structure"})
    @JsonAdapter(StringOrSetAdapter.class)
    public Set<String> structures = new HashSet<>();

    @SerializedName(value = "features", alternate = {"feature"})
    @JsonAdapter(StringOrSetAdapter.class)
    public Set<String> features = new HashSet<>();

    @SerializedName("structure_radius")
    public Integer structureRadius;

    @SerializedName("biome_radius")
    public Integer biomeRadius;

    @SerializedName("feature_radius")
    public Integer featureRadius;

    @SerializedName("radius")
    public Integer radius;

    public transient CompoundTag parsedInputNbt;

    @SerializedName("min_x")
    public String minX;
    @SerializedName("max_x")
    public String maxX;
    @SerializedName("min_y")
    public String minY;
    @SerializedName("max_y")
    public String maxY;
    @SerializedName("min_z")
    public String minZ;
    @SerializedName("max_z")
    public String maxZ;

    @SerializedName("keep_states")
    public boolean keepStates = true;
    @SerializedName("keep_nbt")
    public boolean keepNbt = true;
    @SerializedName("retrogen")
    public Boolean retrogen = null;
    @SerializedName("player_blocks")
    public Boolean playerBlocks = null;
    @SerializedName("not")
    public ReplacementRule not;

    @SerializedName("state_properties")
    public Map<String, String> stateProperties = new HashMap<>();

    @SerializedName("output_state_properties")
    public Map<String, String> outputStateProperties = new HashMap<>();

    @SerializedName("randomize_properties")
    public List<String> randomizeProperties = new ArrayList<>();

    @SerializedName("neighbors")
    @JsonAdapter(NeighborsAdapter.class)
    public Map<String, List<String>> neighbors = new HashMap<>();
    @SerializedName("probability")
    public Float probability = null;
    @SerializedName("remove")
    public boolean remove = false;

    public transient Integer cachedMinX, cachedMaxX;
    public transient Integer cachedMinY, cachedMaxY;
    public transient Integer cachedMinZ, cachedMaxZ;
    public transient Integer cachedMinXOffset, cachedMaxXOffset;
    public transient Integer cachedMinYOffset, cachedMaxYOffset;
    public transient Integer cachedMinZOffset, cachedMaxZOffset;

    public transient Set<Identifier> parsedBiomes;
    public transient Set<Identifier> parsedDimensions;
    public transient Set<Identifier> parsedStructures;
    public transient Set<Identifier> parsedFeatures;
    public transient Map<String, Pattern> compiledFeaturePatterns;
    public transient CompoundTag parsedOutputNbt;
    private transient List<Block> outputBlocks;
    private transient Set<Block> inputBlocks;
    private transient boolean isOutputSelf = false;

    @Nullable
    public List<Block> getOutputBlocks() {
        if (outputBlocks == null && !isOutputSelf) {
            if (remove) {
                outputBlocks = List.of(Blocks.AIR);
            } else {
                List<String> combinedOutputs = new ArrayList<>();
                if (output != null) combinedOutputs.add(output);
                if (outputs != null && !outputs.isEmpty()) combinedOutputs.addAll(outputs);

                if (combinedOutputs.isEmpty()) {
                    isOutputSelf = true;
                    return null;
                }

                boolean isSelf = false;
                for (String out : combinedOutputs) {
                    if (out.equalsIgnoreCase("self") || out.equalsIgnoreCase("this")) {
                        isSelf = true;
                        break;
                    }
                }

                if (isSelf) {
                    isOutputSelf = true;
                    return null;
                } else {
                    outputBlocks = new ArrayList<>();
                    for (String outStr : combinedOutputs) {
                        Identifier id = Identifier.tryParse(outStr);
                        if (id != null && BuiltInRegistries.BLOCK.containsKey(id)) {
                            outputBlocks.add(CompatUtil.getBlock(id));
                        } else {
                            Constants.LOG.warn("Could not find output block '{}' in the registry. It will be ignored.", outStr);
                        }
                    }
                }
            }
        }
        return outputBlocks;
    }

    public Set<Block> getInputBlocks() {
        if (inputBlocks == null) {
            resolveBlocks();
        }
        return inputBlocks;
    }

    public void resolveBlocks() {
        inputBlocks = new HashSet<>();
        for (String id : inputs) {
            if (id.startsWith("#")) {
                Identifier rl = Identifier.tryParse(id.substring(1));
                if (rl != null) {
                    TagKey<Block> tagKey = TagKey.create(Registries.BLOCK, rl);
                    BuiltInRegistries.BLOCK.getTagOrEmpty(tagKey)
                            .forEach(holder -> inputBlocks.add(holder.value()));
                }
            } else if (id.contains("*")) {
                String regex = id.replace("*", ".*");
                BuiltInRegistries.BLOCK.entrySet().stream()
                        .filter(entry -> CompatUtil.keyId(entry.getKey()).toString().matches(regex))
                        .map(java.util.Map.Entry::getValue)
                        .forEach(inputBlocks::add);
            } else {
                Identifier rl = Identifier.tryParse(id);
                if (rl != null && BuiltInRegistries.BLOCK.containsKey(rl)) {
                    inputBlocks.add(CompatUtil.getBlock(rl));
                } else {
                    Constants.LOG.warn("Could not find block '{}' in the registry. It will be ignored.", id);
                }
            }
        }

        parsedBiomes = new HashSet<>();
        if (biomes != null) biomes.forEach(s -> {
            Identifier rl = Identifier.tryParse(s);
            if (rl != null) parsedBiomes.add(rl);
        });

        parsedDimensions = new HashSet<>();
        if (dimensions != null) dimensions.forEach(s -> {
            Identifier rl = Identifier.tryParse(s);
            if (rl != null) parsedDimensions.add(rl);
        });

        parsedStructures = new HashSet<>();
        if (structures != null) structures.forEach(s -> {
            Identifier rl = Identifier.tryParse(s);
            if (rl != null) parsedStructures.add(rl);
        });

        parsedFeatures = new HashSet<>();
        compiledFeaturePatterns = new HashMap<>();
        if (features != null) features.forEach(s -> {
            if (s == null || s.isEmpty()) return;
            if (s.contains("*") && !s.startsWith("#")) {
                compiledFeaturePatterns.put(s, Pattern.compile(s.replace("*", ".*")));
                return;
            }
            String clean = s.startsWith("#") ? s.substring(1) : s;
            Identifier rl = Identifier.tryParse(clean);
            if (rl != null) parsedFeatures.add(rl);
        });

        if (outputNbt != null && !outputNbt.trim().isEmpty()) {
            try {
                parsedOutputNbt = CompatUtil.parseNbt(outputNbt);
            } catch (Exception e) {
                Constants.LOG.error("Failed to parse output_nbt for rule: {}", outputNbt, e);
            }
        }

        if (inputNbt != null && !inputNbt.trim().isEmpty()) {
            try {
                parsedInputNbt = CompatUtil.parseNbt(inputNbt);
            } catch (Exception e) {
                Constants.LOG.error("Failed to parse input_nbt for rule: {}", inputNbt, e);
            }
        }

        if (itemReplacements != null) {
            itemReplacements.removeIf(itemReplacement -> {
                if (itemReplacement == null) return true;
                if (itemReplacement.match_id == null || itemReplacement.match_id.isBlank()
                        || itemReplacement.replace_id == null || itemReplacement.replace_id.isBlank()) {
                    Constants.LOG.error("Skipping item replacement missing 'match_id' or 'replace_id' (match_id={}, replace_id={})",
                            itemReplacement.match_id, itemReplacement.replace_id);
                    return true;
                }
                itemReplacement.compileMatchPattern();
                return false;
            });
            for (ItemReplacement itemReplacement : itemReplacements) {
                if (itemReplacement.replaceNbt != null && !itemReplacement.replaceNbt.trim().isEmpty()) {
                    try {
                        itemReplacement.parsedReplaceNbt = CompatUtil.parseNbt(itemReplacement.replaceNbt);
                    } catch (Exception e) {
                        Constants.LOG.error("Failed to parse replace_nbt for item replacement: {}", itemReplacement.replaceNbt, e);
                    }
                }
            }
        }

        parseToCache(minX, v -> cachedMinX = v, v -> cachedMinXOffset = v);
        parseToCache(maxX, v -> cachedMaxX = v, v -> cachedMaxXOffset = v);
        parseToCache(minY, v -> cachedMinY = v, v -> cachedMinYOffset = v);
        parseToCache(maxY, v -> cachedMaxY = v, v -> cachedMaxYOffset = v);
        parseToCache(minZ, v -> cachedMinZ = v, v -> cachedMinZOffset = v);
        parseToCache(maxZ, v -> cachedMaxZ = v, v -> cachedMaxZOffset = v);

        this.getOutputBlocks();

        if (not != null) not.resolveBlocks();
        if (additionalBlocks != null) {
            for (AdditionalBlock ab : additionalBlocks) {
                ab.getOutputBlocks();
            }
        }
    }

    public boolean shouldRunRetrogen() {
        if (retrogen != null) return retrogen;
        return biomes.isEmpty() && structures.isEmpty() && features.isEmpty();
    }

    public boolean shouldRunPlayerBlocks() {
        if (playerBlocks != null) return playerBlocks;
        return biomes.isEmpty() && structures.isEmpty() && features.isEmpty();
    }

    public int getStructureRadius() {
        if (structureRadius != null) return Math.max(0, structureRadius);
        if (radius != null) return Math.max(0, radius);
        return 0;
    }

    public int getBiomeRadius() {
        if (biomeRadius != null) return Math.max(0, biomeRadius);
        if (radius != null) return Math.max(0, radius);
        return 0;
    }

    public int getFeatureRadius() {
        if (featureRadius != null) return Math.max(0, featureRadius);
        if (radius != null) return Math.max(0, radius);
        return 0;
    }

    private void parseToCache(String val, Consumer<Integer> absSetter, Consumer<Integer> offsetSetter) {
        if (val == null || val.trim().isEmpty()) return;
        try {
            String clean = val.replace(" ", "");
            if (clean.contains("spawn")) {
                String offsetStr = clean.replace("spawn", "");
                int offset = offsetStr.isEmpty() ? 0 : Integer.parseInt(offsetStr);
                offsetSetter.accept(offset);
            } else {
                absSetter.accept(Integer.parseInt(clean));
            }
        } catch (NumberFormatException e) {
            Constants.LOG.error("Invalid coordinate value in rule: {}", val);
        }
    }
}