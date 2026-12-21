package com.riftwalk.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * 0.3.7.16 (CurseForge issue 4: "Changing pages in the guide book causes a crash"): a guide book's multiblock page
 * makes a block entity of its own for the machine's block, tells it it is in the player's world at a place where
 * no such block is, and asks its renderer to draw it. A machine's renderer reads the world round the block entity
 * (its floor, its lights, its neighbours); an error part way through a drawing leaves the vertex buffer half filled,
 * which takes the game down when the page is finished. Such a stand-in is not drawn at all: the page shows the floor
 * plan, which is what it is for.
 */
public final class InWorld {
   private InWorld() {
   }

   /** False for a block entity that says it is in the player's world but is not the one standing there. */
   public static boolean is(BlockEntity be) {
      Level l = be.getLevel();
      if (l == null) {
         return false;
      }
      return l != Minecraft.getInstance().level || l.getBlockEntity(be.getBlockPos()) == be;
   }
}
