package com.shiver.laggoggles.extra;

import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin;

import java.util.Map;

@IFMLLoadingPlugin.Name("LagGogglesDirectTicks")
@IFMLLoadingPlugin.MCVersion("1.12.2")
@IFMLLoadingPlugin.SortingIndex(1001) // FMLDeobfTweaker is 1000; owners/descriptors use SRG class names.
// Do not exclude the runtime hooks: Forge still has to remap their Minecraft references.
@IFMLLoadingPlugin.TransformerExclusions("com.shiver.laggoggles.extra.asm.")
public final class DirectTickPlugin implements IFMLLoadingPlugin {
    @Override
    public String[] getASMTransformerClass() {
        return new String[] { "com.shiver.laggoggles.extra.asm.DirectTickTransformer" };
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
    public String getAccessTransformerClass() {
        return null;
    }

    @Override
    public void injectData(Map<String, Object> data) {}
}
