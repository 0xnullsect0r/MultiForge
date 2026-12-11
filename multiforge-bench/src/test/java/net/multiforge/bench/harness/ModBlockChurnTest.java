/*
 * MultiForge — Copyright (c) 2026 MultiForge authors.
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, version 3.
 * This program is distributed in the hope that it will be useful, but
 * WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package net.multiforge.bench.harness;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ModBlockChurnTest {

    @Test
    void scanKeepsOnlyPlaceableModdedBlocks(@TempDir Path mods) throws IOException {
        jar(
                mods.resolve("machines.jar"),
                "assets/machines/blockstates/crusher.json", // placeable: has an item model
                "assets/machines/models/item/crusher.json",
                "assets/machines/blockstates/crusher_frame.json", // technical: no item
                "assets/machines/blockstates/big_tnt.json", // unsafe on any server
                "assets/machines/models/item/big_tnt.json",
                "assets/minecraft/blockstates/stone.json", // Vanilla
                "assets/minecraft/models/item/stone.json");
        // An item model in another jar of the same mod still counts.
        jar(mods.resolve("machines-items.jar"), "assets/machines/items/pump.json");
        jar(mods.resolve("machines-blocks.jar"), "assets/machines/blockstates/pump.json");
        Files.writeString(mods.resolve("broken.jar"), "not a jar");

        assertThat(ModBlockChurn.scan(mods)).containsExactly("machines:crusher", "machines:pump");
    }

    private static void jar(Path path, String... entries) throws IOException {
        try (OutputStream out = Files.newOutputStream(path);
                ZipOutputStream zip = new ZipOutputStream(out)) {
            for (String entry : entries) {
                zip.putNextEntry(new ZipEntry(entry));
                zip.write("{}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        }
    }
}
