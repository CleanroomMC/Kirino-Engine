package com.cleanroommc.kirino;

import com.cleanroommc.common.CleanroomEnvironment;
import com.cleanroommc.kirino.config.KirinoConfig;
import com.cleanroommc.kirino.utils.ReflectionUtils;
import com.google.common.base.Preconditions;
import net.minecraft.launchwrapper.Launch;
import net.minecraftforge.fml.relauncher.FMLInjectionData;
import net.minecraftforge.fml.relauncher.Side;

import java.io.File;
import java.nio.file.Path;

public final class KirinoTestConfig {

    private KirinoTestConfig() {
    }

    public static synchronized void initialize(Path home) throws ClassNotFoundException {
        CleanroomEnvironment.setSide(Side.CLIENT);
        var homeField = Preconditions.checkNotNull(ReflectionUtils.getField(FMLInjectionData.class, "minecraftHome", File.class));
        File previousHome = (File) homeField.get();
        File previousLaunch = Launch.minecraftHome;
        try {
            homeField.set(home.toFile());
            Launch.minecraftHome = home.toFile();
            Class.forName(KirinoConfig.class.getName(), true, KirinoConfig.class.getClassLoader());
        } finally {
            homeField.set(previousHome);
            Launch.minecraftHome = previousLaunch;
        }
    }
}
