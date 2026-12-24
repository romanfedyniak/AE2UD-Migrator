package com.ae2udmigrator.ae2fc;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.init.Bootstrap;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.JsonToNBT;
import net.minecraft.nbt.NBTException;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.Constants;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import appeng.api.migration.LegacyRewrites;
import appeng.api.migration.MigrationLog;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;

public final class FluidAssemblerTest {

    private static final String ID = "ae2fc:fluid_assembler";

    private final List<String> lost = new ArrayList<>();

    @BeforeAll
    public static void bootstrap() {
        Bootstrap.register();
        GenericStack.setWrapper(new GenericStack.Wrapper() {
            @Override
            public ItemStack wrap(final AEKey what, final long amount) {
                return ItemStack.EMPTY;
            }

            @Override
            public boolean isWrapped(final ItemStack stack) {
                return false;
            }

            @Override
            public GenericStack unwrap(final ItemStack stack) {
                return null;
            }
        });
        LegacyRewrites.addTileRewriter(ID, Ae2fcInterfaces::assembler);
    }

    @BeforeEach
    public void start() {
        LegacyRewrites.startWorld(new MigrationLog() {
            @Override
            public void note(final String message) {
            }

            @Override
            public void lost(final String message) {
                FluidAssemblerTest.this.lost.add(message);
            }

            @Override
            public void failed(final String what, final NBTTagCompound original, final Throwable error) {
                throw new AssertionError(what, error);
            }
        });
    }

    @AfterEach
    public void stop() {
        LegacyRewrites.stopWorld();
    }

    @Test
    public void aRunningCraftGivesWhatItWasMaking() throws NBTException {
        final NBTTagCompound tile = rewrite("progress:10,"
                + "gridInv:{Items:[{Slot:0,id:\"minecraft:sand\",Count:1b,Damage:0s}],Size:9},"
                + "output:{Items:[{Slot:0,id:\"minecraft:stone\",Count:1b,Damage:0s}],Size:1},"
                + "myPlan:{id:\"ae2fc:dense_craft_encoded_pattern\",Count:1b,Damage:0s,tag:{crafting:1b,"
                + "in:[{id:\"minecraft:sand\",Count:1b,Damage:0s}],"
                + "out:[{id:\"minecraft:stone\",Count:8b,Damage:0s},{}]}},");

        assertEquals("[minecraft:stone x8]", spilled(tile).toString());
        assertEquals(0, this.lost.size());
        assertFalse(tile.hasKey("myPlan"));
    }

    @Test
    public void aCraftWithNoReadableResultIsLogged() throws NBTException {
        final NBTTagCompound tile = rewrite("myPlan:{id:\"ae2fc:dense_craft_encoded_pattern\",Count:1b,Damage:0s},");

        assertEquals(0, spilled(tile).size());
        assertEquals(1, this.lost.size());
    }

    @Test
    public void anIdleAssemblerGivesOnlyWhatItHadNotHandedBack() throws NBTException {
        final NBTTagCompound tile = rewrite("");

        assertEquals("[minecraft:dirt x3]", spilled(tile).toString());
        assertEquals(0, this.lost.size());
    }

    private static NBTTagCompound rewrite(final String craft) throws NBTException {
        final String waiting = craft.isEmpty() ? "{id:\"minecraft:dirt\",Count:3b,Damage:0s}" : "";
        return LegacyRewrites.rewriteTile(JsonToNBT.getTagFromJson(
                "{id:\"" + ID + "\",x:1,y:2,z:3," + craft + "waitingToSend:[" + waiting + "]}"));
    }

    private static List<String> spilled(final NBTTagCompound tile) {
        final NBTTagList saved = tile.getTagList(LegacyRewrites.SPILL_KEY, Constants.NBT.TAG_COMPOUND);
        final List<String> stacks = new ArrayList<>();
        for (int i = 0; i < saved.tagCount(); i++) {
            final NBTTagCompound stack = saved.getCompoundTagAt(i);
            stacks.add(stack.getString("id") + " x" + stack.getByte("Count"));
        }
        return stacks;
    }
}
