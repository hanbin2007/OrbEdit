package com.orbedit.proxy;

import com.orbedit.client.OrbEditHud;
import com.orbedit.client.OrbEditKeybinds;
import com.orbedit.command.OeCommand;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.common.MinecraftForge;

public class ClientProxy extends CommonProxy {
    @Override
    public void preInit(FMLPreInitializationEvent event) {
        super.preInit(event);
    }

    @Override
    public void init(FMLInitializationEvent event) {
        super.init(event);
        ClientCommandHandler.instance.registerCommand(new OeCommand());
        OrbEditKeybinds.register();
        FMLCommonHandler.instance().bus().register(new OrbEditKeybinds());
        MinecraftForge.EVENT_BUS.register(new OrbEditHud());
    }

    @Override
    public void postInit(FMLPostInitializationEvent event) {
        super.postInit(event);
    }
}
