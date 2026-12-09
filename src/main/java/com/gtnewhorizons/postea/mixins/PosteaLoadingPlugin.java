package com.gtnewhorizons.postea.mixins;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.gtnewhorizon.gtnhmixins.IEarlyMixinLoader;

import cpw.mods.fml.relauncher.FMLLaunchHandler;
import cpw.mods.fml.relauncher.IFMLLoadingPlugin;

@IFMLLoadingPlugin.MCVersion("1.7.10")
public final class PosteaLoadingPlugin implements IEarlyMixinLoader, IFMLLoadingPlugin {

    @Override
    public String[] getASMTransformerClass() {
        return null;
    }

    @Override
    public String getAccessTransformerClass() {
        return null;
    }

    @Override
    public String getModContainerClass() {
        return null;
    }

    @Override
    public String getSetupClass() {
        return null;
    }

    @Override
    public void injectData(Map<String, Object> data) {}

    @Override
    public String getMixinConfig() {
        return "mixins.postea.early.json";
    }

    @Override
    public List<String> getMixins(Set<String> loadedCoreMods) {
        final List<String> mixins = new ArrayList<>();
        mixins.add("MixinItemStack");
        mixins.add("MixinFluidStack");
        mixins.add("MixinFluidRegistry");
        mixins.add("MixinChunk");
        mixins.add("MixinEntityPlayer");
        mixins.add("MixinEntityPlayerMP");
        mixins.add("MixinAnvilChunkLoader");
        mixins.add("MixinNBTTagList");
        mixins.add("MixinSaveHandler");
        mixins.add("MixinMinecraftServer");
        if (FMLLaunchHandler.side()
            .isClient()) {
            mixins.add("MixinIntegratedPlayerList");
            mixins.add("MixinIntegratedServer");
        }
        return mixins;
    }
}
