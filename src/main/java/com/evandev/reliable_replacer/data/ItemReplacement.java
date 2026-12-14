package com.evandev.reliable_replacer.data;

import com.google.gson.annotations.SerializedName;
import net.minecraft.nbt.CompoundTag;

import java.util.regex.Pattern;

public class ItemReplacement {
    public String list_name = "Items";
    public String match_id;
    public String replace_id;
    @SerializedName("replace_nbt")
    public String replaceNbt;
    @SerializedName("probability")
    public Float probability = null;

    public transient CompoundTag parsedReplaceNbt;
    public transient Pattern matchPattern;

    public void compileMatchPattern() {
        StringBuilder regex = new StringBuilder();
        String[] parts = match_id.split("\\*", -1);
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) regex.append(".*");
            if (!parts[i].isEmpty()) regex.append(Pattern.quote(parts[i]));
        }
        matchPattern = Pattern.compile(regex.toString());
    }
}