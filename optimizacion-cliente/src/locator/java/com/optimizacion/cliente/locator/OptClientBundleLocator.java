package com.optimizacion.cliente.locator;

import com.mojang.logging.LogUtils;
import cpw.mods.jarhandling.JarContents;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforgespi.language.IModInfo;
import net.neoforged.neoforgespi.locating.IDependencyLocator;
import net.neoforged.neoforgespi.locating.IDiscoveryPipeline;
import net.neoforged.neoforgespi.locating.IModFile;
import net.neoforged.neoforgespi.locating.IncompatibleFileReporting;
import net.neoforged.neoforgespi.locating.ModFileDiscoveryAttributes;
import org.apache.maven.artifact.versioning.ArtifactVersion;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;
import org.slf4j.Logger;

import java.io.IOException;
import java.net.URI;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Cargador inteligente todo-en-uno para optimizacion-cliente.
 * - Si el usuario ya tiene cualquiera de los mods incluidos (o incompatibles como Embeddium/Oculus),
 *   omite la copia interna para evitar crashes por mod duplicado.
 * - Si el jar se coloca por error en un servidor dedicado, omite los mods graficos de cliente.
 */
public final class OptClientBundleLocator implements IDependencyLocator {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String BUNDLED_DIR = "META-INF/bundled";

    @Override
    public int getPriority() {
        // Debe ejecutarse antes de JarInJarDependencyLocator (prioridad 0) para que este resuelva los jarJar internos.
        return 1000;
    }

    @Override
    public void scanMods(List<IModFile> loadedMods, IDiscoveryPipeline pipeline) {
        Map<String, ArtifactVersion> present = collectPresentMods(loadedMods);
        boolean isClient = FMLEnvironment.dist.isClient();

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
                LOGGER.warn("[OptBundle] No se encontro {} dentro del jar.", BUNDLED_DIR);
                return;
            }

            List<String> loadedNames = new ArrayList<>();
            List<String> skippedNames = new ArrayList<>();

            if (!present.containsKey("optimizacion_cliente")) {
                if (mountBundled(bundledDir.resolve("00-optimizacion-cliente-mod.jar"), pipeline)) {
                    loadedNames.add("optimizacion_cliente");
                }
            }
            if (!isClient) {
                LOGGER.warn("[OptBundle] optimizacion-cliente detectado en servidor dedicado; se omiten mods de cliente y se mantienen los parches/mods de servidor.");
            }

            boolean hasEmbeddium = present.containsKey("embeddium") || present.containsKey("rubidium");
            boolean hasOculus = present.containsKey("oculus");
            boolean incompatibleSodiumDep = isVersionBelow(present.get("iris"), "1.8.13")
                    || isVersionBelow(present.get("iceberg"), "1.3.3")
                    || isVersionBelow(present.get("veil"), "4.3.3")
                    || isVersionBelow(present.get("simplebedrockmodel"), "2.6.4");

            boolean sodiumLoaded = present.containsKey("sodium");
            if (isClient && !sodiumLoaded && !hasEmbeddium && !incompatibleSodiumDep) {
                if (mountBundled(bundledDir.resolve("sodium.jar"), pipeline)) {
                    sodiumLoaded = true;
                    loadedNames.add("sodium");
                }
            } else if (isClient) {
                skippedNames.add("sodium");
            }

            if (isClient && sodiumLoaded && !present.containsKey("iris") && !hasOculus && !hasEmbeddium
                    && !isVersionBelow(present.get("sodium"), "0.8.0")) {
                if (mountBundled(bundledDir.resolve("iris.jar"), pipeline)) {
                    loadedNames.add("iris");
                }
            } else if (isClient) {
                skippedNames.add("iris");
            }

            if (isClient) {
                tryLoad(bundledDir, "immediatelyfast.jar", "immediatelyfast", present, pipeline, loadedNames, skippedNames);
                tryLoad(bundledDir, "dynamic_fps.jar", "dynamic_fps", present, pipeline, loadedNames, skippedNames, "fpsreducer");
                tryLoad(bundledDir, "borderlesswindow.jar", "borderlesswindow", present, pipeline, loadedNames, skippedNames);
                tryLoad(bundledDir, "entityculling.jar", "entityculling", present, pipeline, loadedNames, skippedNames);
                tryLoad(bundledDir, "badoptimizations.jar", "badoptimizations", present, pipeline, loadedNames, skippedNames);
                tryLoad(bundledDir, "modelfix.jar", "modelfix", present, pipeline, loadedNames, skippedNames);
                tryLoad(bundledDir, "fastipping.jar", "fastipping", present, pipeline, loadedNames, skippedNames);
                tryLoad(bundledDir, "lambdynamiclights.jar", "lambdynlights", present, pipeline, loadedNames, skippedNames,
                        "sodiumdynamiclights", "ryoamiclights");
            }

            // Mods seguros en cliente y servidor
            tryLoad(bundledDir, "distanthorizons.jar", "distanthorizons", present, pipeline, loadedNames, skippedNames);
            tryLoad(bundledDir, "lithium.jar", "lithium", present, pipeline, loadedNames, skippedNames, "canary", "radium");
            tryLoad(bundledDir, "ferritecore.jar", "ferritecore", present, pipeline, loadedNames, skippedNames);
            tryLoad(bundledDir, "modernfix.jar", "modernfix", present, pipeline, loadedNames, skippedNames);
            tryLoad(bundledDir, "alltheleaks.jar", "alltheleaks", present, pipeline, loadedNames, skippedNames);
            tryLoad(bundledDir, "clumps.jar", "clumps", present, pipeline, loadedNames, skippedNames);
            tryLoad(bundledDir, "packetfixer.jar", "packetfixer", present, pipeline, loadedNames, skippedNames);

            LOGGER.info("[OptBundle] Cargados {} mods integrados ({}). Omitidos por existir o incompatibilidad: {}",
                    loadedNames.size(), String.join(", ", loadedNames),
                    skippedNames.isEmpty() ? "ninguno" : String.join(", ", skippedNames));
        } catch (IOException ex) {
            throw new IllegalStateException("Error abriendo mods integrados en optimizacion-cliente", ex);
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
            Map<String, ArtifactVersion> present,
            IDiscoveryPipeline pipeline,
            List<String> loadedNames,
            List<String> skippedNames,
            String... alternativeModIds
    ) {
        if (present.containsKey(modId)) {
            skippedNames.add(modId);
            return;
        }
        for (String alt : alternativeModIds) {
            if (present.containsKey(alt)) {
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
            LOGGER.warn("[OptBundle] Falta el recurso integrado: {}", jarPath);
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

    private static Map<String, ArtifactVersion> collectPresentMods(List<IModFile> loadedMods) {
        Map<String, ArtifactVersion> map = new HashMap<>();
        for (IModFile modFile : loadedMods) {
            for (IModInfo info : modFile.getModInfos()) {
                map.putIfAbsent(info.getModId(), info.getVersion());
            }
        }
        return map;
    }

    private static boolean isVersionBelow(ArtifactVersion installed, String minimum) {
        if (installed == null) {
            return false;
        }
        return installed.compareTo(new DefaultArtifactVersion(minimum)) < 0;
    }

    private static Path locateServiceRoot() {
        var cs = OptClientBundleLocator.class.getProtectionDomain().getCodeSource();
        if (cs == null || cs.getLocation() == null) {
            throw new IllegalStateException("CodeSource no disponible para OptClientBundleLocator.");
        }
        try {
            return Paths.get(cs.getLocation().toURI());
        } catch (Exception ex) {
            throw new IllegalStateException("No se pudo resolver la ruta de optimizacion-cliente: " + cs.getLocation(), ex);
        }
    }

    @Override
    public String toString() {
        return "optimizacion_cliente_bundle";
    }
}
