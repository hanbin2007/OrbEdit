package com.orbedit.proxy;

import com.orbedit.command.DebugCommand;
import com.orbedit.core.OrbEditServerEvents;
import com.orbedit.net.OrbEditNetwork;
import com.orbedit.structure.Blueprints;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;

import java.io.File;

public class CommonProxy {
    public void preInit(FMLPreInitializationEvent event) {
        OrbEditNetwork.init();
        File runDir = event.getModConfigurationDirectory().getParentFile();
        Blueprints.DIR = new File(new File(runDir, "orbedit"), "blueprints");
    }

    public void init(FMLInitializationEvent event) {
        FMLCommonHandler.instance().bus().register(new OrbEditServerEvents());
    }

    public void postInit(FMLPostInitializationEvent event) {}

    public void serverStarting(FMLServerStartingEvent event) {
        event.registerServerCommand(new DebugCommand());
    }
}
