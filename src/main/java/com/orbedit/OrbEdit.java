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
    dependencies = "required-after:falsepatternlib;required-after:worldedit",
    acceptableRemoteVersions = "*"
)
public class OrbEdit {

    public static final String MODID = "orbedit";
    public static final String NAME = "OrbEdit";
    public static final String VERSION = "0.1.0";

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
