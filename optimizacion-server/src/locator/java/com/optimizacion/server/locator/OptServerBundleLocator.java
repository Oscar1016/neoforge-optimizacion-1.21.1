package com.optimizacion.server.locator;

import com.mojang.logging.LogUtils;
import cpw.mods.jarhandling.JarContents;
import net.neoforged.neoforgespi.language.IModInfo;
import net.neoforged.neoforgespi.locating.IDependencyLocator;
import net.neoforged.neoforgespi.locating.IDiscoveryPipeline;
import net.neoforged.neoforgespi.locating.IModFile;
import net.neoforged.neoforgespi.locating.IncompatibleFileReporting;
import net.neoforged.neoforgespi.locating.ModFileDiscoveryAttributes;
import org.slf4j.Logger;

import java.io.IOException;
import java.net.URI;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Cargador inteligente todo-en-uno para optimizacion-server.
 * Evita conflictos si el servidor ya tiene alguno de los mods incluidos en mods/.
 */
public final class OptServerBundleLocator implements IDependencyLocator {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String BUNDLED_DIR = "META-INF/bundled";

    @Override
    public int getPriority() {
        return 1000;
    }

    @Override
    public void scanMods(List<IModFile> loadedMods, IDiscoveryPipeline pipeline) {
        Set<String> present = new HashSet<>();
        for (IModFile modFile : loadedMods) {
            for (IModInfo info : modFile.getModInfos()) {
                present.add(info.getModId());
            }
        }

        Path root = locateServiceRoot();
        FileSystem outerJarFs = null;
        try {
            Path bundledDir;
            if (Files.isRegularFile(root)) {
                outerJarFs = FileSystems.newFileSystem(root);
                bundledDir = outerJarFs.getPath(BUNDLED_DIR);
            } else {
                bundledDir = root.resolve(BUNDLED_DIR);
            }

            if (!Files.isDirectory(bundledDir)) {
                LOGGER.warn("[OptServerBundle] No se encontro {} dentro del jar.", BUNDLED_DIR);
                return;
            }

            List<String> loadedNames = new ArrayList<>();
            List<String> skippedNames = new ArrayList<>();

            tryLoad(bundledDir, "00-optimizacion-server-mod.jar", "optimizacion_server", present, pipeline, loadedNames, skippedNames);
            tryLoad(bundledDir, "distanthorizons.jar", "distanthorizons", present, pipeline, loadedNames, skippedNames);
            tryLoad(bundledDir, "chunky.jar", "chunky", present, pipeline, loadedNames, skippedNames);
            tryLoad(bundledDir, "lithium.jar", "lithium", present, pipeline, loadedNames, skippedNames, "canary", "radium");
            tryLoad(bundledDir, "ferritecore.jar", "ferritecore", present, pipeline, loadedNames, skippedNames);
            tryLoad(bundledDir, "modernfix.jar", "modernfix", present, pipeline, loadedNames, skippedNames);
            tryLoad(bundledDir, "alltheleaks.jar", "alltheleaks", present, pipeline, loadedNames, skippedNames);
            tryLoad(bundledDir, "clumps.jar", "clumps", present, pipeline, loadedNames, skippedNames);
            tryLoad(bundledDir, "packetfixer.jar", "packetfixer", present, pipeline, loadedNames, skippedNames);

            LOGGER.info("[OptServerBundle] Cargados {} mods integrados ({}). Omitidos por existir: {}",
                    loadedNames.size(), String.join(", ", loadedNames),
                    skippedNames.isEmpty() ? "ninguno" : String.join(", ", skippedNames));
        } catch (IOException ex) {
            throw new IllegalStateException("Error abriendo mods integrados en optimizacion-server", ex);
        } finally {
            // Se deja abierto intencionalmente mientras este activo: los mods montados via jij:// siguen leyendo del jar
            // durante todo el arranque y la sesion; solo cerramos si ya habia quedado cerrado o sin abrir por completo.
            if (outerJarFs != null && !outerJarFs.isOpen()) {
                try {
                    outerJarFs.close();
                } catch (IOException ignored) {
                }
            }
        }
    }

    private static void tryLoad(
            Path bundledDir,
            String fileName,
            String modId,
            Set<String> present,
            IDiscoveryPipeline pipeline,
            List<String> loadedNames,
            List<String> skippedNames,
            String... alternativeModIds
    ) {
        if (present.contains(modId)) {
            skippedNames.add(modId);
            return;
        }
        for (String alt : alternativeModIds) {
            if (present.contains(alt)) {
                skippedNames.add(modId + "(por " + alt + ")");
                return;
            }
        }
        if (mountBundled(bundledDir.resolve(fileName), pipeline)) {
            loadedNames.add(modId);
        }
    }

    private static boolean mountBundled(Path jarPath, IDiscoveryPipeline pipeline) {
        if (!Files.exists(jarPath)) {
            LOGGER.warn("[OptServerBundle] Falta el recurso integrado: {}", jarPath);
            return false;
        }
        try {
            String ssp = jarPath.toAbsolutePath().toUri().getRawSchemeSpecificPart();
            URI uri = new URI("jij:" + ssp).normalize();
            FileSystem fs = FileSystems.newFileSystem(uri, Map.of("packagePath", jarPath));
            JarContents contents = JarContents.of(fs.getPath("/"));
            return pipeline.addJarContent(contents, ModFileDiscoveryAttributes.DEFAULT, IncompatibleFileReporting.WARN_ALWAYS).isPresent();
        } catch (Exception ex) {
            throw new IllegalStateException("No se pudo montar mod integrado " + jarPath.getFileName(), ex);
        }
    }

    private static Path locateServiceRoot() {
        var cs = OptServerBundleLocator.class.getProtectionDomain().getCodeSource();
        if (cs == null || cs.getLocation() == null) {
            throw new IllegalStateException("CodeSource no disponible para OptServerBundleLocator.");
        }
        try {
            return Paths.get(cs.getLocation().toURI());
        } catch (Exception ex) {
            throw new IllegalStateException("No se pudo resolver la ruta de optimizacion-server: " + cs.getLocation(), ex);
        }
    }

    @Override
    public String toString() {
        return "optimizacion_server_bundle";
    }
}
