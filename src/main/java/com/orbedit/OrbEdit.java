package com.orbedit;

import com.orbedit.proxy.CommonProxy;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.Mod.EventHandler;
import cpw.mods.fml.common.SidedProxy;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;

@Mod(
    modid = OrbEdit.MODID,
    name = OrbEdit.NAME,
    version = OrbEdit.VERSION,
    // WorldEdit is the only hard dependency: it is a real FML @Mod (modid "worldedit") and it
    // itself hard-requires FalsePatternLib, so whenever worldedit is present fplib's classes are
    // already on the classpath. In the GTNH/RFB stack FalsePatternLib is loaded as a *library*
    // (via the "FalsePatternLib DepLoader"), NOT as an FML @Mod, so "required-after:falsepatternlib"
    // can never be satisfied and would block OrbEdit from loading. Keep it as a soft "after:" so
    // load-ordering is still respected in packs where fplib happens to register as a mod.
    dependencies = "required-after:worldedit;after:falsepatternlib",
    acceptableRemoteVersions = "*"
)
public class OrbEdit {

    public static final String MODID = "orbedit";
    public static final String NAME = "OrbEdit";
    public static final String VERSION = "1.0.0";

    @Mod.Instance(MODID)
    public static OrbEdit instance;

    @SidedProxy(
        clientSide = "com.orbedit.proxy.ClientProxy",
        serverSide = "com.orbedit.proxy.CommonProxy"
    )
    public static CommonProxy proxy;

    @EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        proxy.preInit(event);
    }

    @EventHandler
    public void init(FMLInitializationEvent event) {
        proxy.init(event);
    }

    @EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        proxy.postInit(event);
    }

    @EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        proxy.serverStarting(event);
    }
}
