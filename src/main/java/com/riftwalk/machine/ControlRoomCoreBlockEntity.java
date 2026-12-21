package com.riftwalk.machine;

import com.riftwalk.RiftConfig;
import com.riftwalk.RiftWalkMod;
import com.riftwalk.compat.MachineLines;
import com.riftwalk.compat.controlling.ConsoleSync;
import com.riftwalk.compat.controlling.ControllingConsoles;
import com.riftwalk.compat.controlling.RemoteConsoles;
import com.riftwalk.compat.create.CreateHook;
import com.riftwalk.registry.ModBlockEntities;
import com.riftwalk.registry.ModBlocks;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;

/**
 * 3.2 (owner: "control room should be a dedicated structure that can expand as more machines link to it for space as
 * needed, cables running to other machines"; answers: it builds a new bay itself; cables both laid and drawn; linked
 * by cable or by shard): the Control Room Core and the room it keeps.
 *
 * The room is a hall: a left wall, an entrance section with the core in it, then one bay per machine, then an end
 * wall. Each bay is as wide as its machine's consoles need (two more than the number of consoles, five at least); its
 * consoles stand on pedestals against the back wall, a block off the floor, the operator facing them, stamped with the
 * machine's designs and its status screen. A cable tray runs under the ceiling along the back wall; every bay has a
 * Control Room Port in its back wall, and the entrance one more.
 *
 * A machine gets a bay when a Rift Shard tuned to it is used on the core (or on a port), or when Rift Cable runs from
 * any port to any block of it. A free bay that is wide enough is used first; otherwise the room grows: the end wall
 * comes down, a bay is built, the end wall goes up past it. It only builds into air, plants, snow and natural ground
 * (dug out), never through anything else, and says what is in the way. Each linked bay does what a Rift Relay does for
 * its machine: the machine's chunk is kept loaded and its channels are on the Redstone Link network round the bay,
 * from any distance or dimension. A bay linked by cable goes quiet while the cable is cut. Sneak-use a bay's port twice
 * to take its machine out (the consoles are cleared; the bay is free for the next machine).
 *
 * Bays linked by shard have their cable drawn (ControlRoomCoreRenderer): to the machine when it is in the same
 * dimension and near, otherwise up the back wall to an uplink on the roof.
 */
public class ControlRoomCoreBlockEntity extends BlockEntity {
   // ---- the room's shape, in room coordinates: x along the hall (to the right of the way the room faces), y up from
   // the floor, z from the front wall (0) to the back wall (7). The left wall is x = 0; the entrance is x 1 to 5 (the
   // door at x 3), the core stands at (3, 1, 3). Interior is z 1 to 6, y 1 to 4; the ceiling is y 5.
   static final int BACK = 7, CEIL = 5, ENTRY_END = 6, CORE_X = 3, CORE_Z = 3, MIN_BAY = 5;

   /** Ports of every loaded room, for a port's use (which room, which bay). */
   private static final Map<GlobalPos, BlockPos> PORTS = new HashMap<>();

   public static final class Bay {
      int start, width;
      /** 3.4: the row of a tiered room (0 nearest the supervisor's platform). */
      int row;
      /** 3.5: a station built with the room for one kind of machine ("" for a bay made for a machine). */
      String station = "";
      /** 3.5.2: taken out at the STATIONS console: kept free (not linked again by itself) until CYCLE. */
      boolean hold;
      // 3.6: for the overview wall (sent to the client): two status lines and whether the machine is in alarm
      boolean alarm;
      String line0 = "", line1 = "";
      // not saved: machines of the station's kind found in range, and the one picked at its port
      List<BlockPos> found = List.of();
      int pick;
      @Nullable
      ResourceKey<Level> dim;
      @Nullable
      BlockPos machine;
      String kind = "";
      boolean cable;
      String title = "";
      // not saved
      boolean live, connected = true;
      boolean run;       // 0.3.7.14: the machine is doing something (charging, open, field up), not just linked
      @Nullable
      ResourceKey<Level> ticketDim;
      long ticketChunk = Long.MIN_VALUE;

      boolean free() {
         return this.machine == null;
      }
   }

   private Direction facing = Direction.NORTH;
   private boolean built;
   /**
    * 3.4: which kind of room: 1 the 3.2 hall (rooms built before 3.4 stay halls), 2 the tiered room. Rows and width
    * of a tiered room, and where its overview screens stand.
    */
   private int layout = 3;
   private int rows, width = T_W0;
   private final List<BlockPos> screens = new ArrayList<>();
   private int endX = ENTRY_END;
   private final List<Bay> bays = new ArrayList<>();
   private long blockedSaidAt = -1000L;
   @Nullable
   private BlockPos armedPort;
   private long armedAt;
   /** Machines cabled to the room at the last look. */
   private Set<BlockPos> cabled = Set.of();

   public ControlRoomCoreBlockEntity(BlockPos p, BlockState s) {
      super(ModBlockEntities.CONTROL_ROOM_CORE.get(), p, s);
   }

   // ---- geometry
   public Direction facing() {
      return this.facing;
   }

   private Direction right() {
      return this.facing.getClockWise();
   }

   /** The world position of a room coordinate. */
   BlockPos at(int x, int y, int z) {
      return this.worldPosition.relative(this.right(), x - CORE_X).relative(this.facing, z - CORE_Z).above(y - 1);
   }

   private BlockPos port(Bay b) {
      if (this.layout >= 2) {
         return this.tat(b.start, tFloorRow(b.row) + 1, tLine(b.row));
      }
      return this.at(b.start + b.width / 2, 1, BACK);
   }

   /**
    * Every port of the room: the entrance's and each bay's, all in the back wall, which never moves (cable laid behind
    * the room is never in the way of a new bay; an end wall would be).
    */
   List<BlockPos> ports() {
      if (this.layout >= 2) {
         return this.tPorts();
      }
      List<BlockPos> out = new ArrayList<>();
      out.add(this.at(CORE_X, 1, BACK));
      for (Bay b : this.bays) {
         out.add(this.port(b));
      }
      return out;
   }

   public List<Bay> bays() {
      return this.bays;
   }

   // ---- materials (dark gunmetal, a little gold, warm light)
   private static final BlockState FLOOR = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
   private static final BlockState WALL = Blocks.DEEPSLATE_TILES.defaultBlockState();
   private static final BlockState GLASS = Blocks.GRAY_STAINED_GLASS.defaultBlockState();
   private static final BlockState PILLAR = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
   private static final BlockState GOLD = Blocks.GOLD_BLOCK.defaultBlockState();
   private static final BlockState LIGHT = Blocks.OCHRE_FROGLIGHT.defaultBlockState();
   private static final BlockState TRAY = Blocks.IRON_BARS.defaultBlockState();

   /** May the room build here? Air, plants, snow, leaves and natural ground (it is dug out); nothing else. */
   static boolean clearable(BlockState s) {
      return s.isAir() || s.canBeReplaced() || s.is(BlockTags.LEAVES) || s.is(BlockTags.DIRT) || s.is(BlockTags.BASE_STONE_OVERWORLD)
         || s.is(BlockTags.SAND) || s.is(Blocks.GRAVEL) || s.is(BlockTags.SNOW) || s.is(BlockTags.TERRACOTTA) || s.is(Blocks.CLAY)
         || s.is(BlockTags.FLOWERS) || s.is(Blocks.SHORT_GRASS) || s.is(Blocks.TALL_GRASS) || s.is(Blocks.FERN);
   }

   /** The first block in the way of building room x from x0 to x1 (all z, all y), or null. Skips the core itself. */
   @Nullable
   private BlockPos blocked(Level l, int x0, int x1) {
      for (int x = x0; x <= x1; x++) {
         for (int z = 0; z <= BACK; z++) {
            for (int y = 0; y <= CEIL; y++) {
               BlockPos p = this.at(x, y, z);
               if (p.equals(this.worldPosition)) {
                  continue;
               }
               if (!clearable(l.getBlockState(p))) {
                  return p;
               }
            }
         }
      }
      return null;
   }

   private void set(Level l, int x, int y, int z, BlockState s) {
      BlockPos p = this.at(x, y, z);
      if (!p.equals(this.worldPosition) && l.getBlockState(p) != s) {
         l.setBlock(p, s, 3);
      }
   }

   /** Ground under the floor and walls: nothing floats (filled down to the ground, six blocks at most). */
   private void foundation(Level l, int x, int z) {
      for (int d = 1; d <= 6; d++) {
         BlockPos p = this.at(x, 0, z).below(d);
         if (!l.getBlockState(p).canBeReplaced()) {
            return;
         }
         l.setBlock(p, WALL, 3);
      }
   }

   /** One slice of hall at x: floor, front wall with windows, back wall, ceiling, air inside. */
   private void slice(Level l, int x, boolean door, boolean tray, boolean light) {
      for (int z = 0; z <= BACK; z++) {
         this.set(l, x, 0, z, z == 0 || z == BACK ? WALL : FLOOR);
         this.foundation(l, x, z);
         this.set(l, x, CEIL, z, light && z == CORE_Z ? LIGHT : WALL);
      }
      for (int y = 1; y < CEIL; y++) {
         this.set(l, x, y, 0, door && y <= 2 ? Blocks.AIR.defaultBlockState() : (y == 2 || y == 3 ? GLASS : WALL));
         this.set(l, x, y, BACK, WALL);
         for (int z = 1; z < BACK; z++) {
            this.set(l, x, y, z, tray && y == 4 && z == BACK - 1 ? TRAY : Blocks.AIR.defaultBlockState());
         }
      }
   }

   /** A pillar between two sections (where an end wall was). */
   private void pillar(Level l, int x) {
      for (int z = 0; z <= BACK; z++) {
         this.set(l, x, 0, z, z == 0 || z == BACK ? WALL : FLOOR);
         this.foundation(l, x, z);
         this.set(l, x, CEIL, z, WALL);
      }
      for (int y = 1; y < CEIL; y++) {
         this.set(l, x, y, 0, y == 4 ? GOLD : PILLAR);
         this.set(l, x, y, BACK, y == 4 ? GOLD : PILLAR);
         for (int z = 1; z < BACK; z++) {
            this.set(l, x, y, z, y == 4 && z == BACK - 1 ? TRAY : Blocks.AIR.defaultBlockState());
         }
      }
   }

   private void endWall(Level l, int x) {
      for (int z = 0; z <= BACK; z++) {
         for (int y = 0; y <= CEIL; y++) {
            this.set(l, x, y, z, WALL);
         }
         this.foundation(l, x, z);
      }
   }

   private void leftWall(Level l) {
      for (int z = 0; z <= BACK; z++) {
         for (int y = 0; y <= CEIL; y++) {
            this.set(l, 0, y, z, WALL);
         }
         this.foundation(l, 0, z);
      }
   }

   /**
    * The Builder Stick's control room: the left wall, the entrance with the core, the end wall. Null if it was built,
    * else the block in the way.
    */
   @Nullable
   public BlockPos buildEntrance(ServerLevel l, Direction f) {
      if (this.layout >= 2) {
         return this.tBuild(l, f);
      }
      this.facing = f;
      BlockPos in = this.blocked(l, 0, ENTRY_END);
      if (in != null) {
         return in;
      }
      this.leftWall(l);
      for (int x = 1; x < ENTRY_END; x++) {
         this.slice(l, x, x == CORE_X, false, x == CORE_X);
      }
      this.set(l, CORE_X, 1, BACK, ModBlocks.ROOM_PORT.get().defaultBlockState());
      this.endWall(l, ENTRY_END);
      this.endX = ENTRY_END;
      this.built = true;
      this.changed();
      return null;
   }

   // ---- 3.4: the tiered room (owner: "1 2 5 i want the room to cubically expand so more rows are added like the qserf
   // room 6 7"): an overview wall at the front, rows of bays stepping down towards it, the supervisor's platform at the
   // back with the core, an entrance vestibule behind. Room coordinates (tat): x across (to the right of the way the room
   // faces), z forward from the back wall (0) towards the overview wall, y up from the platform's floor (0). The core
   // stands at (3, 1, 2). The platform is z 1 to 3; row k is z 4+4k to 7+4k, its floor y -1-k (each row a step lower
   // than the one behind, so every row sees the overview wall over the row in front), its consoles on the line z 6+4k;
   // the front aisle is two deep at the last row's floor, the overview wall after it. The ceiling is y 5 all through
   // (rows further forward have more headroom). x 1 is a stair down through the rows (kept clear); bays stand from x 2.
   // It grows wider first (to 25 across), then a row deeper (and one step lower) at a time: it grows in every direction.
   static final int T_W0 = 13, T_WMAX = 25, T_RMAX = 6, T_CEIL = 5;

   BlockPos tat(int x, int y, int z) {
      return this.worldPosition.relative(this.right(), x - 3).relative(this.facing, z - 2).above(y - 1);
   }

   static int tFloorRow(int k) {
      return -1 - k;
   }

   static int tLine(int k) {
      return 6 + 4 * k;
   }

   private int tFront() {
      return 6 + 4 * this.rows;
   }

   /** The floor height at z (the platform, a row, or the front aisle). */
   private int tFloor(int z) {
      if (z <= 3) {
         return 0;
      }
      if (z < 4 + 4 * this.rows) {
         return tFloorRow((z - 4) / 4);
      }
      return -this.rows;
   }

   // ---- 3.6 (owner: "Should we switch to the control room being a custom model? i mean the building being custom with
   // create control inside", then "do it"): layout 3, the designed room. The tiered room's plan, built of the room's own
   // blocks (RoomBlocks): wall panels with a gold band under the ceiling and pillars at each row, tread-plate floors, an
   // acoustic ceiling with light panels (red while any machine is in alarm), the overview wall as one big screen the
   // core draws on (ControlRoomCoreRenderer), camera screens and a shift board on the left wall, steps and a gold rail,
   // tinted windows, and an alarm beacon in each of the overview wall's top corners. Rooms built before 3.6 keep theirs.
   public boolean designed() {
      return this.layout == 3;
   }

   private BlockState wallState() {
      return this.designed() ? ModBlocks.ROOM_WALL.get().defaultBlockState() : WALL;
   }

   private BlockState floorState() {
      return this.designed() ? ModBlocks.ROOM_FLOOR.get().defaultBlockState() : FLOOR;
   }

   /** A designed room's wall block at (x, y, z) (side, back or front wall). */
   private BlockState designedWall(int x, int y, int z) {
      int front = this.tFront();
      if (y == T_CEIL - 1) {
         return ModBlocks.ROOM_WALL_TRIM.get().defaultBlockState();
      }
      if (z == front && x >= 2 && x <= this.width - 1 && y >= -this.rows + 1 && y <= T_CEIL - 2) {
         return ModBlocks.ROOM_SCREEN.get().defaultBlockState();
      }
      if ((x == 0 || x == this.width + 1) && (z % 4 == 0 || z == front)) {
         return ModBlocks.ROOM_PILLAR.get().defaultBlockState();
      }
      return ModBlocks.ROOM_WALL.get().defaultBlockState();
   }

   /** Where a designed room's ceiling has a light panel. */
   private boolean ceilingLight(int x, int z) {
      return z % 3 == 1 && (x % 4 == 2) && x >= 2 && x <= this.width - 1;
   }

   private void tset(Level l, int x, int y, int z, BlockState s) {
      BlockPos p = this.tat(x, y, z);
      // 3.6.4: while /riftwalk room update rebuilds the room, blocks the owner put in it are left where they are
      if (this.updating && !ours(l.getBlockState(p)) && !clearable(l.getBlockState(p))) {
         return;
      }
      if (!p.equals(this.worldPosition) && l.getBlockState(p) != s) {
         l.setBlock(p, s, 3);
      }
   }

   /** Ours to build over: what clearable() allows, and the room's own blocks (an old front or side wall, its screens). */
   private static boolean ours(BlockState s) {
      return s.is(Blocks.DEEPSLATE_TILES) || s.is(Blocks.POLISHED_DEEPSLATE) || s.is(Blocks.GRAY_STAINED_GLASS) || s.is(Blocks.POLISHED_BLACKSTONE_BRICKS)
         || s.is(Blocks.LIGHT) || s.is(Blocks.IRON_BARS) || s.is(Blocks.POLISHED_DEEPSLATE_STAIRS) || s.is(ModBlocks.ROOM_PORT.get()) || s.is(ModBlocks.BAY_LIGHT.get())
         || roomBlock(s) || s.is(ModBlocks.RIFT_PEDESTAL.get())
         || ControllingConsoles.isConsole(s);
   }

   static boolean roomBlock(BlockState s) {
      return s.is(ModBlocks.ROOM_WALL.get()) || s.is(ModBlocks.ROOM_WALL_TRIM.get()) || s.is(ModBlocks.ROOM_PILLAR.get()) || s.is(ModBlocks.ROOM_FLOOR.get())
         || s.is(ModBlocks.ROOM_CEILING.get()) || s.is(ModBlocks.ROOM_SCREEN.get()) || s.is(ModBlocks.ROOM_LIGHT.get()) || s.is(ModBlocks.ROOM_BEACON.get())
         || s.is(ModBlocks.ROOM_CAMERA.get()) || s.is(ModBlocks.ROOM_SHIFT.get()) || s.is(ModBlocks.ROOM_STEP.get()) || s.is(ModBlocks.ROOM_RAIL.get())
         || s.is(ModBlocks.ROOM_GLASS.get());
   }

   /** The first block in the way of the room from x0 to x1 and z0 to z1 (floor level down to y0, up to the ceiling). */
   @Nullable
   private BlockPos tBlocked(Level l, int x0, int x1, int z0, int z1, int y0) {
      for (int x = x0; x <= x1; x++) {
         for (int z = z0; z <= z1; z++) {
            for (int y = y0; y <= T_CEIL; y++) {
               BlockPos p = this.tat(x, y, z);
               BlockState st = l.getBlockState(p);
               if (!p.equals(this.worldPosition) && !clearable(st) && !ours(st)) {
                  return p;
               }
            }
         }
      }
      return null;
   }

   private void tFoundation(Level l, int x, int y, int z) {
      for (int d = 1; d <= 6; d++) {
         BlockPos p = this.tat(x, y, z).below(d);
         if (!l.getBlockState(p).canBeReplaced()) {
            return;
         }
         l.setBlock(p, this.wallState(), 3);
      }
   }

   /** One column of the room at (x, z): a side wall, the back wall, the overview wall, or the floor with air over it. */
   private void tColumn(Level l, int x, int z) {
      int f = this.tFloor(z), front = this.tFront();
      boolean side = x == 0 || x == this.width + 1;
      if (z == 0 || z == front || side) {
         int y0 = z == front ? -this.rows : (z == 0 ? 0 : f);
         for (int y = y0; y <= T_CEIL; y++) {
            this.tset(l, x, y, z, this.designed() ? this.designedWall(x, y, z) : WALL);
         }
         this.tFoundation(l, x, y0, z);
         return;
      }
      this.tset(l, x, f, z, this.floorState());
      this.tFoundation(l, x, f, z);
      for (int y = f + 1; y < T_CEIL; y++) {
         this.tset(l, x, y, z, Blocks.AIR.defaultBlockState());
      }
      this.tset(l, x, T_CEIL, z, !this.designed() ? WALL
         : (this.ceilingLight(x, z) ? ModBlocks.ROOM_LIGHT.get().defaultBlockState() : ModBlocks.ROOM_CEILING.get().defaultBlockState()));
   }

   /** Build x0..x1 by z0..z1, then what goes on it: the stair, the platform rail, the ports, the cove lights. */
   private void tRegion(Level l, int x0, int x1, int z0, int z1) {
      for (int x = x0; x <= x1; x++) {
         for (int z = z0; z <= z1; z++) {
            this.tColumn(l, x, z);
         }
      }
      int front = this.tFront();
      for (int z = Math.max(z0, 1); z <= Math.min(z1, front - 1); z++) {
         // the cove lights: hidden light along both edges of the ceiling (no fixture to glare on the panels)
         if (z % 3 == 0) {
            this.tset(l, 1, T_CEIL - 1, z, Blocks.LIGHT.defaultBlockState().setValue(BlockStateProperties.LEVEL, 11));
            this.tset(l, this.width, T_CEIL - 1, z, Blocks.LIGHT.defaultBlockState().setValue(BlockStateProperties.LEVEL, 11));
         }
      }
      // the platform's rail, a step's edge, and the stair down through the rows at x 1
      for (int x = Math.max(x0, 2); x <= Math.min(x1, this.width); x++) {
         if (z0 <= 3 && 3 <= z1) {
            this.tset(l, x, 1, 3, this.designed() ? ModBlocks.ROOM_RAIL.get().defaultBlockState().setValue(RoomBlocks.Faced.FACING, this.facing) : TRAY);
         }
      }
      for (int k = 0; k < this.rows; k++) {
         int z = 4 + 4 * k;
         if (z >= z0 && z <= z1 && x0 <= 1 && 1 <= x1) {
            this.tset(l, 1, tFloorRow(k) + 1, z, this.designed() ? ModBlocks.ROOM_STEP.get().defaultBlockState().setValue(RoomBlocks.Faced.FACING, this.facing.getOpposite())
               : Blocks.POLISHED_DEEPSLATE_STAIRS.defaultBlockState().setValue(net.minecraft.world.level.block.StairBlock.FACING, this.facing.getOpposite()));
         }
         if (x0 <= 0 && z0 <= 5 + 4 * k && 5 + 4 * k <= z1) {
            // a port in the left wall at each row (the left wall never moves: cable laid along it stays out of the way)
            this.tset(l, 0, tFloorRow(k) + 1, 5 + 4 * k, ModBlocks.ROOM_PORT.get().defaultBlockState());
         }
      }
      if (x0 <= 0 && z0 <= 2 && 2 <= z1) {
         this.tset(l, 0, 1, 2, ModBlocks.ROOM_PORT.get().defaultBlockState());
      }
      if (this.designed()) {
         // a camera screen in the left wall at each row (beside the row's port), the shift board on the platform
         Direction in = this.right();
         for (int k = 0; k < this.rows; k++) {
            if (x0 <= 0 && z0 <= tLine(k) && tLine(k) <= z1) {
               this.tset(l, 0, tFloorRow(k) + 2, tLine(k), ModBlocks.ROOM_CAMERA.get().defaultBlockState().setValue(RoomBlocks.Faced.FACING, in));
               this.tset(l, 0, tFloorRow(k) + 2, tLine(k) + 1, ModBlocks.ROOM_CAMERA.get().defaultBlockState().setValue(RoomBlocks.Faced.FACING, in));
            }
         }
         if (x0 <= 0 && z0 <= 1 && 1 <= z1) {
            this.tset(l, 0, 2, 1, ModBlocks.ROOM_SHIFT.get().defaultBlockState().setValue(RoomBlocks.Faced.FACING, in));
            this.tset(l, 0, 3, 1, ModBlocks.ROOM_SHIFT.get().defaultBlockState().setValue(RoomBlocks.Faced.FACING, in));
         }
         // the beacons in the overview wall's top corners (any left mid-room by the room growing are taken down)
         for (int bx = 1; bx <= this.width; bx++) {
            for (int bz = 1; bz < front; bz++) {
               if ((bx == 1 || bx == this.width) && bz == front - 1) {
                  continue;
               }
               if (l.getBlockState(this.tat(bx, T_CEIL - 1, bz)).is(ModBlocks.ROOM_BEACON.get())) {
                  this.tset(l, bx, T_CEIL - 1, bz, Blocks.AIR.defaultBlockState());
               }
            }
         }
         if (z0 <= front - 1 && front - 1 <= z1) {
            if (x0 <= 1 && 1 <= x1) {
               this.tset(l, 1, T_CEIL - 1, front - 1, ModBlocks.ROOM_BEACON.get().defaultBlockState());
            }
            if (x0 <= this.width && this.width <= x1) {
               this.tset(l, this.width, T_CEIL - 1, front - 1, ModBlocks.ROOM_BEACON.get().defaultBlockState());
            }
         }
      }
   }

   private void tsetQuiet(Level l, int x, int y, int z, BlockState s) {
      l.setBlock(this.tat(x, y, z), s, 2 | 16);
   }

   /** The vestibule behind the back wall: two iron doors with buttons, a window into the room. */
   private void tVestibule(Level l) {
      for (int x = 0; x <= 5; x++) {
         for (int z = -5; z <= 0; z++) {
            boolean wall = x == 0 || x == 5 || z == -5 || z == 0;
            for (int y = -1; y <= 4; y++) {
               BlockState st = y == -1 || y == 4 || wall ? (this.designed() ? (y == 4 && !wall ? ModBlocks.ROOM_CEILING.get().defaultBlockState()
                  : (wall && y == 3 ? ModBlocks.ROOM_WALL_TRIM.get().defaultBlockState() : ModBlocks.ROOM_WALL.get().defaultBlockState())) : WALL) : Blocks.AIR.defaultBlockState();
               if (z == 0 && y > 4) {
                  continue;
               }
               this.tset(l, x, y, z, y == 0 && !wall ? this.floorState() : st);
            }
            this.tFoundation(l, x, -1, z);
         }
      }
      for (int z : new int[]{0, -5}) {
         this.tsetQuiet(l, 2, 1, z, Blocks.IRON_DOOR.defaultBlockState().setValue(net.minecraft.world.level.block.DoorBlock.FACING, this.facing)
            .setValue(net.minecraft.world.level.block.DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER));
         this.tsetQuiet(l, 2, 2, z, Blocks.IRON_DOOR.defaultBlockState().setValue(net.minecraft.world.level.block.DoorBlock.FACING, this.facing)
            .setValue(net.minecraft.world.level.block.DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
         for (int side = -1; side <= 1; side += 2) {
            this.tset(l, 3, 2, z + side, Blocks.POLISHED_BLACKSTONE_BUTTON.defaultBlockState()
               .setValue(net.minecraft.world.level.block.ButtonBlock.FACE, AttachFace.WALL)
               .setValue(net.minecraft.world.level.block.ButtonBlock.FACING, side > 0 ? this.facing : this.facing.getOpposite()));
         }
      }
      BlockState gl = this.designed() ? ModBlocks.ROOM_GLASS.get().defaultBlockState() : GLASS;
      this.tset(l, 4, 2, 0, gl);
      this.tset(l, 4, 3, 0, gl);
      if (this.designed()) {
         this.tset(l, 2, 4, -2, ModBlocks.ROOM_LIGHT.get().defaultBlockState());
      }
   }

   /**
    * 3.5 (owner: "instead of a linkage system ... arrange it with all the console systems already there. And then they
    * auto link if they're detected within like a range"; answers: one station per kind of machine, 512 blocks, pick at
    * the station when two are found, shards and cable still work): the stations a new room is built with, row by row.
    */
   static final String[][] STATIONS = {{"destabilizer", "generator"}, {"spire", "courier", "gate"}, {"loom", "ward"}};
   static final int SCAN_RANGE = 512;
   static final boolean WIRELESS = true;

   /** The Builder Stick's control room (tiered): the platform with the core, the vestibule, a station for every kind of machine, the overview wall. */
   @Nullable
   private BlockPos tBuild(ServerLevel l, Direction f) {
      this.facing = f;
      this.rows = STATIONS.length;
      int wide = T_W0;
      for (String[] row : STATIONS) {
         int x = 2;
         for (String k : row) {
            x += RemoteConsoles.designs(k).size() + 2;
         }
         wide = Math.max(wide, x - 1);
      }
      this.width = wide;
      BlockPos in = this.tBlocked(l, 0, this.width + 1, 0, this.tFront(), -this.rows);
      if (in == null) {
         in = this.tBlocked(l, 0, 5, -5, -1, -1);
      }
      if (in != null) {
         return in;
      }
      this.tVestibule(l);
      this.tRegion(l, 0, this.width + 1, 0, this.tFront());
      this.tVestibule(l);
      this.bays.clear();
      for (int k = 0; k < STATIONS.length; k++) {
         int x = 2;
         for (String kind : STATIONS[k]) {
            Bay b = new Bay();
            b.row = k;
            b.start = x;
            b.width = RemoteConsoles.designs(kind).size() + 2;
            b.station = kind;
            b.kind = kind;
            this.bays.add(b);
            this.tPlaceStation(l, b);
            x += b.width;
         }
      }
      this.built = true;
      this.layout = 3;
      this.changed();
      return null;
   }

   /** A station waiting for its machine: its port, its consoles blank on their pedestals, a placard naming the kind. */
   private void tPlaceStation(ServerLevel l, Bay b) {
      int f = tFloorRow(b.row), z = tLine(b.row), n = RemoteConsoles.designs(b.station).size();
      this.tset(l, b.start, f + 1, z, ModBlocks.ROOM_PORT.get().defaultBlockState());
      for (int i = 0; i < n; i++) {
         int x = b.start + 1 + i;
         this.tset(l, x, f + 1, z, ModBlocks.RIFT_PEDESTAL.get().defaultBlockState());
         BlockState c = ControllingConsoles.block().defaultBlockState();
         if (c.hasProperty(BlockStateProperties.ATTACH_FACE)) {
            c = c.setValue(BlockStateProperties.ATTACH_FACE, AttachFace.FLOOR);
         }
         if (c.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            c = c.setValue(BlockStateProperties.HORIZONTAL_FACING, this.facing);
         }
         if (!ControllingConsoles.isConsole(l.getBlockState(this.tat(x, f + 2, z)))) {
            l.setBlock(this.tat(x, f + 2, z), c, 3);
         }
      }
      this.tset(l, b.start + b.width / 2, T_CEIL, z - 1, ModBlocks.BAY_LIGHT.get().defaultBlockState());
   }

   /**
    * Every five seconds: each free station looks for machines of its kind within 512 blocks (loaded ones, on the link
    * network). One found and not linked here already: it links by itself. More than one: they are listed at the
    * station's port, to pick from.
    */
   private void tScan(ServerLevel l) {
      List<LinkHost> hosts = null;
      for (Bay b : this.bays) {
         if (b.station.isEmpty() || !b.free() || b.hold) {
            continue;
         }
         if (hosts == null) {
            hosts = CreateHook.loadedMachines(l);
         }
         List<BlockPos> found = this.candidates(l, hosts, b.station, null);
         boolean was = !b.found.isEmpty();
         b.found = found;
         if (found.size() == 1) {
            this.give(l, l.dimension(), found.get(0), b.station, false, null);
         } else if (found.size() > 1 && !was) {
            this.say(l, null, Component.translatable("ui.riftwalk.room.found_many", found.size(), b.station.toUpperCase(java.util.Locale.ROOT)));
         }
      }
   }

   /**
    * 3.5.2 (owner: "switch to wireless connection. That way, if it's a very large range, there isn't cables and
    * everything can connect"; answer: the whole dimension): the machines of a kind a station can link to: every loaded
    * one in this dimension that is not linked in this room (and the one given, kept in the list), nearest first.
    */
   private List<BlockPos> candidates(ServerLevel l, @Nullable List<LinkHost> hosts, String kind, @Nullable BlockPos keep) {
      if (hosts == null) {
         hosts = CreateHook.loadedMachines(l);
      }
      List<BlockPos> found = new ArrayList<>();
      for (LinkHost h : hosts) {
         RiftLinkEvents.Machine m = RiftLinkEvents.machineAt(l, h.linkPos());
         if (m != null && m.kind().equals(kind) && (m.pos().equals(keep) || this.bayOf(m.pos(), l.dimension()) == null) && !found.contains(m.pos())) {
            found.add(m.pos().immutable());
         }
      }
      // 3.6.3: and every machine of the kind the world's registry knows in this dimension, near or far, ticking or not
      // (one in a loaded chunk is checked: a machine of that kind still there and formed, else it is forgotten)
      for (BlockPos p : MachineRegistry.of(l, kind)) {
         BlockPos at = p;
         if (l.isLoaded(p)) {
            RiftLinkEvents.Machine m = RiftLinkEvents.machineAt(l, p);
            if (m == null || !m.kind().equals(kind)) {
               MachineRegistry.gone(l, p);
               continue;
            }
            if (!(l.getBlockEntity(m.pos()) instanceof LinkHost h) || !h.linkAlive()) {
               continue;
            }
            at = m.pos();
         }
         if ((at.equals(keep) || this.bayOf(at, l.dimension()) == null) && !found.contains(at)) {
            found.add(at.immutable());
         }
      }
      found.sort(java.util.Comparator.comparingDouble(p -> p.distSqr(this.worldPosition)));
      return found;
   }

   // ---- 3.5.2: the STATIONS console at the supervisor's desk (STATION, CYCLE, ARM + UNLINK)
   private int sel;
   private boolean lastStation, lastCycle, lastUnlink;

   // ---- 3.6.4 (owner: "update command for ctrl room"; answer: both, rebuild and relink)
   private boolean updating;
   private long updateAskedAt = -1000L;

   /** The control room core nearest to a position in a level (cores that ran in the last second), within reach. */
   @Nullable
   public static ControlRoomCoreBlockEntity nearest(ServerLevel l, BlockPos at, int reach) {
      ControlRoomCoreBlockEntity best = null;
      double bd = (double)reach * reach;
      for (Map.Entry<GlobalPos, BlockPos> e : new ArrayList<>(PORTS.entrySet())) {
         if (!e.getKey().dimension().equals(l.dimension())) {
            continue;
         }
         BlockPos c = e.getValue();
         double d = c.distSqr(at);
         if (d <= bd && l.isLoaded(c) && l.getBlockEntity(c) instanceof ControlRoomCoreBlockEntity be && be.built) {
            best = be;
            bd = d;
         }
      }
      return best;
   }

   /**
    * /riftwalk room update: the room put up again to the newest design (walls, floor, lights, the designed blocks, every
    * station's consoles stamped from the current designs, the room's own panels), its links and stations kept. Blocks
    * the owner placed inside are left alone. Asked twice (the second time with confirm, within 30 seconds), since it
    * replaces the consoles. The old 3.2 hall (layout 1) is not rebuilt: a new room from the Builder Stick replaces it.
    */
   public Component update(ServerLevel l, boolean confirm) {
      String at = this.worldPosition.getX() + " " + this.worldPosition.getY() + " " + this.worldPosition.getZ();
      if (this.layout < 2) {
         return Component.translatable("ui.riftwalk.room.update_old", at);
      }
      long now = l.getGameTime();
      if (!confirm || now - this.updateAskedAt > 600L) {
         this.updateAskedAt = now;
         return Component.translatable("ui.riftwalk.room.update_ask", at);
      }
      this.updateAskedAt = -1000L;
      Boolean key = this.remote;
      this.updating = true;
      try {
         this.layout = 3;
         this.tScreens(l);
         this.tVestibule(l);
         this.tRegion(l, 0, this.width + 1, 0, this.tFront());
         this.tVestibule(l);
         for (Bay b : this.bays) {
            if (!b.free()) {
               List<String> ds = RemoteConsoles.designs(b.kind);
               if (ds.size() > b.width - 2) {
                  RiftWalkMod.LOGGER.warn("Rift Walk: room update: the {} station at x {} row {} is {} wide, {} consoles kept of {}", b.kind, b.start, b.row, b.width,
                     b.width - 2, ds.size());
                  ds = ds.subList(0, Math.max(0, b.width - 2));
               }
               this.tPlaceConsoles(l, b, ds);
            } else if (!b.station.isEmpty()) {
               this.tPlaceStation(l, b);
            } else {
               this.tset(l, b.start, tFloorRow(b.row) + 1, tLine(b.row), ModBlocks.ROOM_PORT.get().defaultBlockState());
            }
         }
      } finally {
         this.updating = false;
      }
      String dim = l.dimension().location().toString() + "@";
      KEPT.removeIf(k -> k.startsWith(dim));
      this.remote = null;
      this.master(l, true);
      if (key != null && ControllingConsoles.addon() != null && ControllingConsoles.isConsole(l.getBlockState(this.masterSpot()))) {
         // the master key back where it was
         ConsoleSync.setSignalOf(l, this.masterSpot(), ControllingConsoles.id("room_master", "remote"), key ? 15 : 0);
         this.remote = null;
         this.master(l, true);
      }
      this.links(l, true);
      this.gateSelectors(l, true);
      this.emergencyPanel(l);
      this.tScan(l);
      this.changed();
      int linked = (int)this.bays.stream().filter(b -> !b.free()).count();
      RiftWalkMod.LOGGER.info("Rift Walk: control room at {} updated to the newest design ({} stations, {} linked)", this.worldPosition.toShortString(),
         this.bays.size(), linked);
      return Component.translatable("ui.riftwalk.room.updated", this.bays.size(), linked);
   }

   /** /riftwalk room relink: every free station looks for its machine now (held ones stay as they are). */
   public Component relink(ServerLevel l) {
      for (Bay b : this.bays) {
         b.found = new ArrayList<>();
      }
      this.tScan(l);
      int linked = 0, waiting = 0, choose = 0, held = 0;
      for (Bay b : this.bays) {
         if (!b.free()) {
            linked++;
         } else if (b.hold) {
            held++;
         } else if (b.found.size() > 1) {
            choose++;
         } else if (!b.station.isEmpty()) {
            waiting++;
         }
      }
      RiftWalkMod.LOGGER.info("Rift Walk: control room at {} relinked: {} linked, {} waiting, {} to pick, {} held", this.worldPosition.toShortString(), linked,
         waiting, choose, held);
      return Component.translatable("ui.riftwalk.room.relinked", linked, waiting, choose, held);
   }

   public int testLayout() {
      return this.layout;
   }

   private BlockPos linksSpot() {
      return this.layout >= 2 ? this.tat(5, 2, 2) : this.at(5, 2, 4);
   }

   /** A console of the room's own (the master key, the STATIONS console) stood beside the core if it is missing. */
   private static final java.util.Set<String> KEPT = java.util.concurrent.ConcurrentHashMap.newKeySet();

   private boolean ownConsole(ServerLevel l, BlockPos m, String design) {
      if (ControllingConsoles.isConsole(l.getBlockState(m))) {
         // 3.6.2: brought up to date once a session (a console made before its design changed gets the new layout)
         if (KEPT.add(l.dimension().location() + "@" + m.asLong() + "/" + design)) {
            ControllingConsoles.keep(l, m, this.facing, this.worldPosition, design, 30.0F);
         }
         return true;
      }
      BlockState ped = l.getBlockState(m.below());
      if (!l.getBlockState(m).isAir() || !(ped.isAir() || ped.is(ModBlocks.RIFT_PEDESTAL.get())) || l.getBlockState(m.below(2)).isAir()) {
         return false;
      }
      l.setBlock(m.below(), ModBlocks.RIFT_PEDESTAL.get().defaultBlockState(), 3);
      ControllingConsoles.place(l, m, this.facing, this.worldPosition, design);
      return ControllingConsoles.isConsole(l.getBlockState(m));
   }

   private void links(ServerLevel l, boolean show) {
      BlockPos m = this.linksSpot();
      if (ControllingConsoles.addon() == null || !l.isLoaded(m) || this.bays.isEmpty() || !this.ownConsole(l, m, "room_links")) {
         return;
      }
      Integer st = ConsoleSync.signalOf(l, m, ControllingConsoles.id("room_links", "next"));
      Integer cy = ConsoleSync.signalOf(l, m, ControllingConsoles.id("room_links", "pick"));
      Integer arm = ConsoleSync.signalOf(l, m, ControllingConsoles.id("room_links", "arm"));
      Integer un = ConsoleSync.signalOf(l, m, ControllingConsoles.id("room_links", "disconnect"));
      if (st == null || cy == null || arm == null || un == null) {
         return;
      }
      this.sel = Math.floorMod(this.sel, this.bays.size());
      boolean pressed = false;
      if (st > 0 && !this.lastStation) {
         this.sel = (this.sel + 1) % this.bays.size();
         pressed = true;
         this.say(l, null, this.describe(l, this.bays.get(this.sel)));
      }
      Bay b = this.bays.get(this.sel);
      if (cy > 0 && !this.lastCycle) {
         if (this.cycle(l, b)) {
            this.say(l, null, this.describe(l, b));
         }
         pressed = true;
      }
      if (un > 0 && !this.lastUnlink) {
         if (arm == 0) {
            this.say(l, null, Component.translatable("ui.riftwalk.room.unlink_arm"));
         } else if (!b.free()) {
            String was = b.title;
            this.release(l, b);
            b.hold = true;
            ConsoleSync.setSignalOf(l, m, ControllingConsoles.id("room_links", "arm"), 0);
            RiftWalkMod.LOGGER.info("Rift Walk: control room at {} unlinked station {} ({})", this.worldPosition.toShortString(), this.sel, was);
            this.say(l, null, Component.translatable("ui.riftwalk.room.unlinked", was.isEmpty() ? b.kind.toUpperCase(java.util.Locale.ROOT) : was));
            this.changed();
         }
         pressed = true;
      }
      this.lastStation = st > 0;
      this.lastCycle = cy > 0;
      this.lastUnlink = un > 0;
      if (show || pressed) {
         String kind = !b.station.isEmpty() ? b.station : b.kind;
         String head = (this.sel + 1) + "/" + this.bays.size() + " " + (kind.isEmpty() ? "SPARE" : kind.toUpperCase(java.util.Locale.ROOT));
         String now = b.free() ? "NOT LINKED: PICK" : "LINKED " + (l.dimension().equals(b.dim) ? (int)Math.sqrt(b.machine.distSqr(this.worldPosition)) + "m" : "AWAY");
         ConsoleSync.sync(l, m, "room_links", java.util.Map.of(), head, now);
      }
   }

   // ---- 3.6.2: the gate selector at the end of each gate station (GATE knob, screen, SET)
   private final Map<Integer, Boolean> lastSet = new HashMap<>();

   private void gateSelectors(ServerLevel l, boolean show) {
      if (this.layout < 2 || ControllingConsoles.addon() == null) {
         return;
      }
      List<BlockPos> gates = null;
      for (int i = 0; i < this.bays.size(); i++) {
         Bay b = this.bays.get(i);
         String kind = !b.station.isEmpty() ? b.station : b.kind;
         if (!"gate".equals(kind)) {
            continue;
         }
         BlockPos m = this.tat(b.start + b.width - 1, tFloorRow(b.row) + 2, tLine(b.row));
         if (!l.isLoaded(m) || !this.ownConsole(l, m, "gate_select")) {
            continue;
         }
         Integer k = ConsoleSync.signalOf(l, m, ControllingConsoles.id("gate_select", "gate"));
         Integer set = ConsoleSync.signalOf(l, m, ControllingConsoles.id("gate_select", "set"));
         if (k == null || set == null) {
            continue;
         }
         boolean pressed = set > 0 && !this.lastSet.getOrDefault(i, false);
         this.lastSet.put(i, set > 0);
         if (!show && !pressed) {
            continue;
         }
         if (gates == null) {
            gates = this.candidates(l, null, "gate", null);
            for (Bay o : this.bays) {
               if (!o.free() && "gate".equals(o.kind) && l.dimension().equals(o.dim) && !gates.contains(o.machine)) {
                  gates.add(o.machine);
               }
            }
            gates.sort(java.util.Comparator.comparingDouble(p -> p.distSqr(this.worldPosition)));
         }
         String l1, l2, l3;
         if (gates.isEmpty()) {
            l1 = "NO GATES FOUND";
            l2 = "";
            l3 = "";
         } else {
            BlockPos g = gates.get(Math.floorMod(k, gates.size()));
            String[] lines = MachineLines.get(l, g);
            String name = lines.length > 0 && !lines[0].isBlank() ? lines[0] : "GATE";
            boolean here = !b.free() && g.equals(b.machine);
            Bay other = here ? null : this.bayOf(g, l.dimension());
            l1 = (Math.floorMod(k, gates.size()) + 1) + "/" + gates.size() + " " + name;
            l2 = here ? "THIS STATION" : (other != null ? "ON ANOTHER STATION" : (int)Math.sqrt(g.distSqr(this.worldPosition)) + "m  SET TO LINK");
            l3 = lines.length > 1 ? lines[1] : "";
            if (pressed && !here) {
               if (other != null) {
                  this.say(l, null, Component.translatable("ui.riftwalk.room.gate_taken", name));
               } else {
                  if (!b.free()) {
                     this.release(l, b);
                  }
                  b.hold = false;
                  Give r = this.give(l, l.dimension(), g, "gate", false, null);
                  RiftWalkMod.LOGGER.info("Rift Walk: control room at {} gate selector set station {} to {} ({})", this.worldPosition.toShortString(), i, g.toShortString(), r);
                  this.say(l, null, Component.translatable("ui.riftwalk.room.gate_set", name));
                  l2 = "THIS STATION";
               }
            }
         }
         ConsoleSync.sync(l, m, "gate_select", java.util.Map.of(), l1, l2, l3);
      }
   }

   // ---- 3.6.1: the emergency panel, a console by the pit (at the stair's foot, facing the overview wall). KEY turned and
   // ARM lifted, then STOP pressed: every linked machine gets its emergency stop. STOP without both springs back out
   private boolean lastStop;

   private BlockPos emergencySpot() {
      return this.tat(1, -this.rows + 2, this.tFront() - 2);
   }

   private void emergencyPanel(ServerLevel l) {
      if (this.layout < 2 || this.rows <= 0) {
         return;
      }
      BlockPos m = this.emergencySpot();
      if (ControllingConsoles.addon() == null || !l.isLoaded(m) || !this.ownConsole(l, m, "room_emergency")) {
         return;
      }
      Integer key = ConsoleSync.signalOf(l, m, ControllingConsoles.id("room_emergency", "key"));
      Integer arm = ConsoleSync.signalOf(l, m, ControllingConsoles.id("room_emergency", "arm"));
      Integer stop = ConsoleSync.signalOf(l, m, ControllingConsoles.id("room_emergency", "stop"));
      if (key == null || arm == null || stop == null) {
         return;
      }
      if (stop > 0 && !this.lastStop) {
         if (this.emergency(l, key > 0, arm > 0) < 0) {
            ConsoleSync.setSignalOf(l, m, ControllingConsoles.id("room_emergency", "stop"), 0);
         }
      }
      this.lastStop = stop > 0;
   }

   /** Every linked machine stopped (or, not armed, nothing: -1). Returns how many were stopped. */
   private int emergency(ServerLevel l, boolean key, boolean arm) {
      if (!key || !arm) {
         this.say(l, null, Component.translatable("ui.riftwalk.room.emergency_arm"));
         RiftWalkMod.LOGGER.info("Rift Walk: control room at {} emergency stop refused (key {}, arm {})", this.worldPosition.toShortString(), key, arm);
         return -1;
      }
      int n = 0;
      for (Bay b : this.bays) {
         if (b.free()) {
            continue;
         }
         ServerLevel ml = l.getServer().getLevel(b.dim);
         if (ml != null && ml.isLoaded(b.machine) && ml.getBlockEntity(b.machine) instanceof LinkHost h && h.linkChannels().contains(RiftChannels.ESTOP)) {
            h.linkInput(RiftChannels.ESTOP, 0, 15, 0L);
            n++;
         }
      }
      RiftWalkMod.LOGGER.info("Rift Walk: control room at {} emergency stop: {} machines stopped", this.worldPosition.toShortString(), n);
      this.say(l, null, Component.translatable("ui.riftwalk.room.emergency", n));
      return n;
   }

   /** 3.6.2: what the STATIONS console says about a station: which it is, and what it is linked to or could be. */
   private Component describe(ServerLevel l, Bay b) {
      String kind = !b.station.isEmpty() ? b.station : b.kind;
      String k = kind.isEmpty() ? "SPARE" : kind.toUpperCase(java.util.Locale.ROOT);
      String which = (this.bays.indexOf(b) + 1) + "/" + this.bays.size();
      if (!b.free()) {
         String where = l.dimension().equals(b.dim) ? (int)Math.sqrt(b.machine.distSqr(this.worldPosition)) + " m" : "another dimension";
         return Component.translatable("ui.riftwalk.room.station_linked", which, k, b.title.isEmpty() ? k : b.title, where);
      }
      int found = kind.isEmpty() ? 0 : this.candidates(l, null, kind, null).size();
      return Component.translatable("ui.riftwalk.room.station_free", which, k, found);
   }

   /** CYCLE at the STATIONS console: the selected station linked to the next machine of its kind (or the first one). */
   private boolean cycle(ServerLevel l, Bay b) {
      String kind = !b.station.isEmpty() ? b.station : b.kind;
      if (kind.isEmpty()) {
         return false;
      }
      BlockPos cur = !b.free() && l.dimension().equals(b.dim) ? b.machine : null;
      List<BlockPos> c = this.candidates(l, null, kind, cur);
      if (c.isEmpty() || (cur != null && c.size() == 1)) {
         this.say(l, null, Component.translatable(c.isEmpty() ? "ui.riftwalk.room.cycle_none" : "ui.riftwalk.room.cycle_only", kind.toUpperCase(java.util.Locale.ROOT)));
         return false;
      }
      BlockPos next = cur == null ? c.get(0) : c.get((c.indexOf(cur) + 1) % c.size());
      if (!b.free()) {
         this.release(l, b);
      }
      b.hold = false;
      Give g = this.give(l, l.dimension(), next, kind, false, null);
      RiftWalkMod.LOGGER.info("Rift Walk: control room at {} cycled station {} to {} ({})", this.worldPosition.toShortString(), this.sel, next.toShortString(), g);
      return true;
   }

   /** A free station's port used: step through the machines it found (sneaking: link the one shown). */
   private boolean tPick(ServerPlayer player, Bay b, boolean sneak) {
      if (b.station.isEmpty() || b.found.size() < 2 || !(this.level instanceof ServerLevel sl)) {
         return false;
      }
      if (sneak) {
         BlockPos m = b.found.get(Math.floorMod(b.pick, b.found.size()));
         this.give(sl, sl.dimension(), m, b.station, false, player);
         return true;
      }
      b.pick = Math.floorMod(b.pick + 1, b.found.size());
      BlockPos m = b.found.get(b.pick);
      String[] lines = MachineLines.get(sl, m);
      TimeBubble.bar(player, Component.translatable("ui.riftwalk.room.pick", b.pick + 1, b.found.size(), lines.length > 0 && !lines[0].isBlank() ? lines[0]
         : b.station.toUpperCase(java.util.Locale.ROOT), (int)Math.sqrt(m.distSqr(this.worldPosition)) + " m"));
      return true;
   }

   /** The room made wider (to this.width): its old right wall and new columns built; its old edge lights moved over. */
   private void tWiden(Level l, int ow, int front) {
      this.tRegion(l, ow + 1, this.width + 1, 0, front);
      for (int z = 1; z < front; z++) {
         if (l.getBlockState(this.tat(ow, T_CEIL - 1, z)).is(Blocks.LIGHT)) {
            this.tset(l, ow, T_CEIL - 1, z, Blocks.AIR.defaultBlockState());
         }
      }
   }

   /** Where a row's bays end (the next free x). */
   private int tRowEnd(int k) {
      int end = 2;
      for (Bay b : this.bays) {
         if (b.row == k) {
            end = Math.max(end, b.start + b.width);
         }
      }
      return end;
   }

   /** The ports: the platform's, one in the left wall at each row, and each bay's. */
   private List<BlockPos> tPorts() {
      List<BlockPos> out = new ArrayList<>();
      out.add(this.tat(0, 1, 2));
      for (int k = 0; k < this.rows; k++) {
         out.add(this.tat(0, tFloorRow(k) + 1, 5 + 4 * k));
      }
      for (Bay b : this.bays) {
         out.add(this.port(b));
      }
      return out;
   }

   private Give tGive(ServerLevel l, ResourceKey<Level> dim, BlockPos machine, String kind, boolean byCable, @Nullable ServerPlayer who) {
      List<String> ds = RemoteConsoles.designs(kind);
      String title = this.titleOf(l, dim, machine, kind);
      Bay have = this.bayOf(machine, dim);
      if (have != null) {
         this.say(l, who, Component.translatable("ui.riftwalk.room.already", title));
         return Give.ALREADY;
      }
      int w = ds.size() + 2;
      Bay bay = null;
      // 3.5: its own station first, then any free bay wide enough (not another kind's station)
      for (Bay b : this.bays) {
         if (b.free() && b.station.equals(kind) && b.width >= w) {
            bay = b;
            break;
         }
      }
      for (Bay b : this.bays) {
         if (bay == null && b.free() && b.station.isEmpty() && b.width >= w) {
            bay = b;
         }
      }
      Give how = Give.REUSED;
      if (bay == null) {
         // a row with room for it; else the room wider (to 25 across); else a new row, a step lower, in front
         int row = -1, start = 0;
         for (int k = 0; k < this.rows && row < 0; k++) {
            if (this.tRowEnd(k) + w - 1 <= this.width) {
               row = k;
               start = this.tRowEnd(k);
            }
         }
         if (row < 0 && this.rows > 0 && this.tRowEnd(this.rows - 1) + w - 1 <= T_WMAX) {
            int nw = this.tRowEnd(this.rows - 1) + w - 1;
            BlockPos in = this.tBlocked(l, this.width + 1, nw + 1, 0, this.tFront(), -this.rows);
            if (in != null) {
               return this.tSayBlocked(l, who, title, in);
            }
            int ow = this.width;
            this.width = nw;
            this.tWiden(l, ow, this.tFront());
            row = this.rows - 1;
            start = this.tRowEnd(row);
         }
         if (row < 0) {
            if (this.rows >= T_RMAX) {
               this.say(l, who, Component.translatable("ui.riftwalk.room.full", title));
               return Give.BLOCKED;
            }
            int nw = Math.max(this.width, 2 + w - 1);
            int oldFront = this.tFront();
            BlockPos in = this.tBlocked(l, 0, nw + 1, oldFront - 2, oldFront + 4, -this.rows - 1);
            if (in == null && nw > this.width) {
               in = this.tBlocked(l, this.width + 1, nw + 1, 0, oldFront, -this.rows);
            }
            if (in != null) {
               return this.tSayBlocked(l, who, title, in);
            }
            int ow = this.width;
            this.width = nw;
            this.rows++;
            if (nw > ow) {
               this.tWiden(l, ow, oldFront);
            }
            this.tRegion(l, 0, nw + 1, oldFront - 2, this.tFront());
            row = this.rows - 1;
            start = 2;
         }
         bay = new Bay();
         bay.row = row;
         bay.start = start;
         bay.width = w;
         this.bays.add(bay);
         how = Give.BUILT;
      } else {
         this.tClearConsoles(l, bay);
      }
      bay.dim = dim;
      bay.machine = machine.immutable();
      bay.kind = kind;
      bay.hold = false;
      bay.cable = byCable;
      bay.title = title;
      bay.connected = true;
      this.tPlaceConsoles(l, bay, ds);
      this.tScreens(l);
      l.playSound(null, this.port(bay), SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.7F, 0.8F);
      this.say(l, who, Component.translatable(how == Give.BUILT ? "ui.riftwalk.room.bay_built" : "ui.riftwalk.room.bay_reused", title));
      if (RiftConfig.logActivity()) {
         RiftWalkMod.LOGGER.info("Rift Walk: control room at {} gave {} ({}) a bay in row {} at x {} width {} ({}; room {} wide, {} rows)", this.worldPosition, kind, machine,
            bay.row, bay.start, bay.width, how == Give.BUILT ? "built" : "reused", this.width, this.rows);
      }
      this.changed();
      return how;
   }

   private Give tSayBlocked(ServerLevel l, @Nullable ServerPlayer who, String title, BlockPos in) {
      this.say(l, who, Component.translatable("ui.riftwalk.room.bay_blocked", title, l.getBlockState(in).getBlock().getName(), in.getX() + " " + in.getY() + " " + in.getZ()));
      return Give.BLOCKED;
   }

   /** A bay: its port (a cabinet at desk height), its consoles on pedestals, its light over it. */
   private void tPlaceConsoles(ServerLevel l, Bay bay, List<String> ds) {
      int f = tFloorRow(bay.row), z = tLine(bay.row);
      this.tset(l, bay.start, f + 1, z, ModBlocks.ROOM_PORT.get().defaultBlockState());
      for (int i = 0; i < ds.size(); i++) {
         int x = bay.start + 1 + i;
         this.tset(l, x, f + 1, z, ModBlocks.RIFT_PEDESTAL.get().defaultBlockState());
         BlockState c = ControllingConsoles.block().defaultBlockState();
         if (c.hasProperty(BlockStateProperties.ATTACH_FACE)) {
            c = c.setValue(BlockStateProperties.ATTACH_FACE, AttachFace.FLOOR);
         }
         if (c.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            c = c.setValue(BlockStateProperties.HORIZONTAL_FACING, this.facing);
         }
         BlockPos cp = this.tat(x, f + 2, z);
         l.setBlock(cp, c, 3);
         RemoteConsoles.stamp(l, cp, bay.dim, bay.machine, bay.kind, ds.get(i));
      }
      this.tset(l, bay.start + bay.width / 2, T_CEIL, z - 1, ModBlocks.BAY_LIGHT.get().defaultBlockState());
   }

   private void tClearConsoles(ServerLevel l, Bay bay) {
      int f = tFloorRow(bay.row), z = tLine(bay.row);
      boolean gate = "gate".equals(!bay.station.isEmpty() ? bay.station : bay.kind);
      for (int x = bay.start + 1; x < bay.start + bay.width; x++) {
         if (gate && x == bay.start + bay.width - 1) {
            continue;          // 3.6.2: the gate selector stays
         }
         BlockPos cp = this.tat(x, f + 2, z);
         if (ControllingConsoles.isConsole(l.getBlockState(cp))) {
            l.setBlock(cp, Blocks.AIR.defaultBlockState(), 3);
         }
         BlockPos pp = this.tat(x, f + 1, z);
         if (l.getBlockState(pp).is(ModBlocks.RIFT_PEDESTAL.get())) {
            l.setBlock(pp, Blocks.AIR.defaultBlockState(), 3);
         }
      }
   }

   /**
    * The overview wall: a screen for every machine in the room (its status screen, a console on the wall), across the
    * wall at eye level for the front aisle, a second line above when the first is full. Put up again whenever the room
    * or its machines change (the wall moves forward with each new row).
    */
   private void tScreens(ServerLevel l) {
      for (BlockPos p : this.screens) {
         if (ControllingConsoles.isConsole(l.getBlockState(p))) {
            l.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
         }
      }
      this.screens.clear();
      if (this.designed()) {
         this.changed();
         return;
      }
      int z = this.tFront() - 1, base = -this.rows + 2, per = Math.max(1, this.width / 2), i = 0;
      for (Bay b : this.bays) {
         if (b.free() || i >= per * 2) {
            continue;
         }
         BlockPos p = this.tat(1 + (i % per) * 2 + 1, base + i / per, z);
         i++;
         if (!l.getBlockState(p).isAir()) {
            continue;
         }
         BlockState c = ControllingConsoles.block().defaultBlockState();
         if (c.hasProperty(BlockStateProperties.ATTACH_FACE)) {
            c = c.setValue(BlockStateProperties.ATTACH_FACE, AttachFace.WALL);
         }
         if (c.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            c = c.setValue(BlockStateProperties.HORIZONTAL_FACING, this.facing.getOpposite());
         }
         l.setBlock(p, c, 3);
         if (RemoteConsoles.stamp(l, p, b.dim, b.machine, b.kind, b.kind + "_screens")) {
            this.screens.add(p.immutable());
         }
      }
   }

   private boolean alarmOf(ServerLevel l, Bay b) {
      boolean alarm = false;
      if (!b.free()) {
         ServerLevel ml = l.getServer().getLevel(b.dim);
         if (ml != null && ml.isLoaded(b.machine) && ml.getBlockEntity(b.machine) instanceof LinkHost h) {
            for (com.riftwalk.compat.controlling.AlarmBoards.Alarm a : com.riftwalk.compat.controlling.AlarmBoards.alarms(b.kind)) {
               alarm |= h.linkOutput(a.channel()) > 0;
            }
         }
      }
      return alarm;
   }

   /**
    * 0.3.7.14 (owner: the wall is "green if it's connected, but just a prompt if it's online or running"): whether a
    * linked machine is at work. Read off the outputs every machine already reports to its lamps: a rift or gate
    * open, a charge running up, a field up, a Lance armed, a tube or a ward switched on, a Loom spun up.
    */
   private static final java.util.Set<String> RUN_KEYS = java.util.Set.of("rift_open", "charging", "closing", "bubble", "armed", "locked", "cooling",
      "courier_on", "courier_flight", "ward_on", "ward_live", "gate_on", "gate_pass", "loom_spun", "loom_hold");

   private boolean runningOf(ServerLevel l, Bay b) {
      ServerLevel ml = l.getServer().getLevel(b.dim);
      if (ml != null && ml.isLoaded(b.machine) && ml.getBlockEntity(b.machine) instanceof LinkHost h) {
         for (LinkHost.Channel c : h.linkChannels()) {
            if (!c.input() && RUN_KEYS.contains(c.key()) && h.linkOutput(c) > 0) {
               return true;
            }
         }
      }
      return false;
   }

   private boolean roomAlarm;

   /**
    * 3.6: once a second in a designed room: each bay's status lines and alarm for the overview wall (sent to the client
    * when they change), and the room's alarm lighting (every ceiling light and the beacons red while any machine is).
    */
   private void tWall(ServerLevel l) {
      boolean any = false, sent = false;
      for (Bay b : this.bays) {
         String l0 = "", l1 = "";
         boolean alarm = false;
         if (!b.free()) {
            ServerLevel ml = l.getServer().getLevel(b.dim);
            String[] got = ml == null ? new String[0] : MachineLines.get(ml, b.machine);
            l0 = got.length > 1 ? got[1] : "";
            l1 = got.length > 2 ? got[2] : "";
            alarm = this.alarmOf(l, b);
         }
         boolean run = !b.free() && b.live && this.runningOf(l, b);
         any |= alarm;
         if (alarm != b.alarm || run != b.run || !l0.equals(b.line0) || !l1.equals(b.line1)) {
            b.run = run;
            b.alarm = alarm;
            b.line0 = l0;
            b.line1 = l1;
            sent = true;
         }
      }
      if (any != this.roomAlarm) {
         this.roomAlarm = any;
         int front = this.tFront();
         for (int x = 0; x <= this.width + 1; x++) {
            for (int z = -5; z < front; z++) {
               for (int y : new int[]{T_CEIL, T_CEIL - 1, 4}) {
                  BlockPos p = this.tat(x, y, z);
                  BlockState st = l.getBlockState(p);
                  if ((st.is(ModBlocks.ROOM_LIGHT.get()) || st.is(ModBlocks.ROOM_BEACON.get())) && st.getValue(RoomBlocks.Lamp.ALARM) != any) {
                     l.setBlock(p, st.setValue(RoomBlocks.Lamp.ALARM, any), 3);
                  }
               }
            }
         }
         RiftWalkMod.LOGGER.info("Rift Walk: control room at {} alarm lighting {}", this.worldPosition.toShortString(), any ? "on" : "off");
         sent = true;
      }
      if (sent) {
         this.changed();
      }
   }

   /** For the renderer: what the overview wall shows for one bay. */
   public record WallBay(String kind, String title, String line0, String line1, boolean free, boolean live, boolean alarm, boolean station, boolean hold, boolean running) {
   }

   public List<WallBay> wallBays() {
      List<WallBay> out = new ArrayList<>();
      for (Bay b : this.bays) {
         out.add(new WallBay(!b.station.isEmpty() ? b.station : b.kind, b.title, b.line0, b.line1, b.free(), b.live, b.alarm, !b.station.isEmpty(), b.hold, b.run && b.live));
      }
      return out;
   }

   public int roomWidth() {
      return this.width;
   }

   public int roomRows() {
      return this.rows;
   }

   public boolean roomAlarm() {
      return this.roomAlarm;
   }

   /** A bay's light: warm while all is well, red while its machine has an alarm on. */
   private void tBayLight(ServerLevel l, Bay b) {
      BlockPos p = this.tat(b.start + b.width / 2, T_CEIL, tLine(b.row) - 1);
      BlockState st = l.getBlockState(p);
      if (!st.is(ModBlocks.BAY_LIGHT.get())) {
         return;
      }
      boolean alarm = this.alarmOf(l, b);
      if (st.getValue(BayLightBlock.ALARM) != alarm) {
         l.setBlock(p, st.setValue(BayLightBlock.ALARM, alarm), 3);
      }
   }

   public int testWidth() {
      return this.width;
   }

   public int testRows() {
      return this.rows;
   }

   // ---- bays
   private static int widthFor(String kind) {
      return Math.max(MIN_BAY, RemoteConsoles.designs(kind).size() + 2);
   }

   @Nullable
   Bay bayOf(BlockPos machine, ResourceKey<Level> dim) {
      for (Bay b : this.bays) {
         if (machine.equals(b.machine) && dim.equals(b.dim)) {
            return b;
         }
      }
      return null;
   }

   @Nullable
   private Bay bayAtPort(BlockPos p) {
      for (Bay b : this.bays) {
         if (this.port(b).equals(p)) {
            return b;
         }
      }
      return null;
   }

   /** Result of asking for a bay. */
   public enum Give { BUILT, REUSED, ALREADY, BLOCKED, NOT_BUILT, NO_DESIGNS }

   /**
    * Give a machine a bay: a free one wide enough, or a new one at the end. Says how it went (and, if blocked, what is
    * in the way) to the player if there is one, else to anyone near.
    */
   public Give give(ServerLevel l, ResourceKey<Level> dim, BlockPos machine, String kind, boolean byCable, @Nullable ServerPlayer who) {
      if (!this.built) {
         return Give.NOT_BUILT;
      }
      if (this.layout >= 2) {
         return this.tGive(l, dim, machine, kind, byCable, who);
      }
      List<String> ds = RemoteConsoles.designs(kind);
      if (ds.isEmpty()) {
         return Give.NO_DESIGNS;
      }
      String title = this.titleOf(l, dim, machine, kind);
      Bay have = this.bayOf(machine, dim);
      if (have != null) {
         this.say(l, who, Component.translatable("ui.riftwalk.room.already", title));
         return Give.ALREADY;
      }
      int need = ds.size() + 2;
      Bay bay = null;
      for (Bay b : this.bays) {
         if (b.free() && b.width >= need) {
            bay = b;
            break;
         }
      }
      Give how = Give.REUSED;
      if (bay == null) {
         int w = widthFor(kind);
         int s = this.endX + 1;
         BlockPos in = this.blocked(l, s, s + w);
         if (in != null) {
            this.say(l, who, Component.translatable("ui.riftwalk.room.bay_blocked", title, l.getBlockState(in).getBlock().getName(),
               in.getX() + " " + in.getY() + " " + in.getZ()));
            return Give.BLOCKED;
         }
         // the end wall comes down to a pillar, the bay goes up, the end wall past it
         this.pillar(l, this.endX);
         for (int x = s; x < s + w; x++) {
            this.slice(l, x, false, true, x == s + w / 2);
         }
         this.endWall(l, s + w);
         bay = new Bay();
         bay.start = s;
         bay.width = w;
         this.bays.add(bay);
         this.endX = s + w;
         this.set(l, s + w / 2, 1, BACK, ModBlocks.ROOM_PORT.get().defaultBlockState());
         how = Give.BUILT;
      } else {
         this.clearConsoles(l, bay);
      }
      bay.dim = dim;
      bay.machine = machine.immutable();
      bay.kind = kind;
      bay.hold = false;
      bay.cable = byCable;
      bay.title = title;
      bay.connected = true;
      this.placeConsoles(l, bay, ds);
      l.playSound(null, this.port(bay), SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.7F, 0.8F);
      this.say(l, who, Component.translatable(how == Give.BUILT ? "ui.riftwalk.room.bay_built" : "ui.riftwalk.room.bay_reused", title));
      if (RiftConfig.logActivity()) {
         RiftWalkMod.LOGGER.info("Rift Walk: control room at {} gave {} ({}) a bay at x {} width {} ({})", this.worldPosition, kind, machine, bay.start, bay.width,
            how == Give.BUILT ? "built" : "reused");
      }
      this.changed();
      return how;
   }

   private void placeConsoles(ServerLevel l, Bay bay, List<String> ds) {
      int n = ds.size();
      int x0 = bay.start + (bay.width - n) / 2;
      ServerLevel ml = l.getServer().getLevel(bay.dim);
      for (int i = 0; i < n; i++) {
         int x = x0 + i;
         this.set(l, x, 1, BACK - 1, ModBlocks.RIFT_PEDESTAL.get().defaultBlockState());
         BlockState c = ControllingConsoles.block().defaultBlockState();
         if (c.hasProperty(BlockStateProperties.ATTACH_FACE)) {
            c = c.setValue(BlockStateProperties.ATTACH_FACE, AttachFace.FLOOR);
         }
         if (c.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            c = c.setValue(BlockStateProperties.HORIZONTAL_FACING, this.facing);
         }
         BlockPos cp = this.at(x, 2, BACK - 1);
         l.setBlock(cp, c, 3);
         if (ml != null) {
            RemoteConsoles.stamp(l, cp, bay.dim, bay.machine, bay.kind, ds.get(i));
         }
      }
   }

   private void clearConsoles(ServerLevel l, Bay bay) {
      if (this.layout >= 2) {
         this.tClearConsoles(l, bay);
         return;
      }
      for (int x = bay.start; x < bay.start + bay.width; x++) {
         BlockPos cp = this.at(x, 2, BACK - 1);
         if (ControllingConsoles.isConsole(l.getBlockState(cp))) {
            l.setBlock(cp, Blocks.AIR.defaultBlockState(), 3);
         }
         BlockPos pp = this.at(x, 1, BACK - 1);
         if (l.getBlockState(pp).is(ModBlocks.RIFT_PEDESTAL.get())) {
            l.setBlock(pp, Blocks.AIR.defaultBlockState(), 3);
         }
      }
   }

   /** Take the machine out of a bay: its link let go, its consoles cleared, the bay free. */
   void release(ServerLevel l, Bay bay) {
      this.unrelay(l, bay);
      this.clearConsoles(l, bay);
      bay.machine = null;
      bay.dim = null;
      bay.kind = bay.station;
      bay.title = "";
      bay.cable = false;
      bay.live = false;
      if (this.layout >= 2) {
         if (!bay.station.isEmpty()) {
            this.tPlaceStation(l, bay);
         }
         this.tScreens(l);
      }
      this.changed();
   }

   private String titleOf(ServerLevel l, ResourceKey<Level> dim, BlockPos machine, String kind) {
      ServerLevel ml = l.getServer().getLevel(dim);
      String[] lines = ml == null ? new String[0] : MachineLines.get(ml, machine);
      return lines.length > 0 && !lines[0].isBlank() ? lines[0] : kind.toUpperCase(java.util.Locale.ROOT);
   }

   private void say(ServerLevel l, @Nullable ServerPlayer who, Component c) {
      if (who != null) {
         TimeBubble.bar(who, c);
         return;
      }
      for (ServerPlayer p : l.players()) {
         if (p.blockPosition().distSqr(this.worldPosition) < 48 * 48) {
            TimeBubble.bar(p, c);
         }
      }
   }

   // ---- use
   /** A tuned shard used on the core or a port: give its machine a bay. */
   public void useShard(ServerPlayer player, ItemStack shard) {
      net.minecraft.world.item.component.CustomData cd = shard.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
      if (cd == null || !(this.level instanceof ServerLevel sl)) {
         return;
      }
      CompoundTag t = cd.copyTag();
      if (!t.contains("RiftMachine")) {
         return;
      }
      ResourceKey<Level> d = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(t.getString("RiftDim")));
      this.give(sl, d, BlockPos.of(t.getLong("RiftMachine")), t.getString("RiftKind"), false, player);
   }

   /**
    * 3.4 (owner picked the supervisor's platform): sneak-use the core with an empty hand: the horns of every machine in
    * the room are silenced (their alarm windows keep flashing until acknowledged), and which machines are in alarm is said.
    */
   public void silenceAll(ServerPlayer player) {
      if (!(this.level instanceof ServerLevel sl)) {
         return;
      }
      List<String> alarming = new ArrayList<>();
      for (Bay b : this.bays) {
         ServerLevel ml = b.free() ? null : sl.getServer().getLevel(b.dim);
         if (ml != null && ml.isLoaded(b.machine) && ml.getBlockEntity(b.machine) instanceof LinkHost h && h.linkOutput(RiftChannels.FAULT) > 0) {
            CreateHook.silence(h);
            alarming.add(b.title);
         }
      }
      sl.playSound(null, this.worldPosition, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.6F, 0.8F);
      TimeBubble.bar(player, alarming.isEmpty() ? Component.translatable("ui.riftwalk.room.silence_none")
         : Component.translatable("ui.riftwalk.room.silenced", String.join(", ", alarming)));
   }

   /** Empty hand on the core: what the room holds. */
   // ---- 0.3.7.1: a room built by placing the core (survival)
   @Nullable
   private Direction placedFacing;

   public boolean isBuilt() {
      return this.built;
   }

   public void setPlacedFacing(Direction d) {
      this.placedFacing = d.getAxis().isHorizontal() ? d : Direction.NORTH;
      this.setChanged();
   }

   /**
    * The room put up round this core, facing the way its placer looked (the Builder Stick's build). If something is in
    * the way the core stays bare and says what and where; right-clicking it tries again. Anyone left standing in the
    * room's new blocks is set on the platform beside the core.
    */
   public void placeRoom(ServerLevel l, @Nullable ServerPlayer sp) {
      if (this.built) {
         return;
      }
      Direction f = this.placedFacing != null ? this.placedFacing
         : sp != null && sp.getDirection().getAxis().isHorizontal() ? sp.getDirection() : Direction.NORTH;
      BlockPos in = this.buildEntrance(l, f);
      if (in != null) {
         RiftWalkMod.LOGGER.info("Rift Walk: placed control room core at {}: blocked at {}", this.worldPosition.toShortString(), in.toShortString());
         if (sp != null) {
            TimeBubble.bar(sp, Component.translatable("ui.riftwalk.room.blocked_retry", l.getBlockState(in).getBlock().getName(), in.getX() + " " + in.getY() + " " + in.getZ()));
         }
         return;
      }
      l.playSound(null, this.worldPosition, net.minecraft.sounds.SoundEvents.ANVIL_PLACE, net.minecraft.sounds.SoundSource.BLOCKS, 0.8F, 0.7F);
      for (ServerPlayer p : l.getPlayers(q -> q.distanceToSqr(this.worldPosition.getCenter()) < 48.0 * 48.0)) {
         BlockPos feet = p.blockPosition();
         // 0.3.7.16 (review of what a machine's body blocks changed): only someone a block of the new room has closed in is
         // moved to its door. blocksMotion() is true of every body block, whatever its shape, so a player standing on
         // any machine within 48 blocks was taken there too
         if (!l.noCollision(p, p.getBoundingBox().deflate(0.05))) {
            BlockPos to = this.worldPosition.relative(f.getOpposite());
            p.teleportTo(l, to.getX() + 0.5, to.getY(), to.getZ() + 0.5, java.util.Set.of(), p.getYRot(), p.getXRot());
         }
      }
      if (sp != null) {
         TimeBubble.bar(sp, Component.translatable("item.riftwalk.rift_builder.control_room_built"));
      }
      RiftWalkMod.LOGGER.info("Rift Walk: control room built by placing its core at {} (facing {})", this.worldPosition.toShortString(), f);
   }

   public void tell(ServerPlayer player) {
      int n = 0, live = 0;
      for (Bay b : this.bays) {
         if (!b.free()) {
            n++;
            live += b.live ? 1 : 0;
         }
      }
      TimeBubble.bar(player, this.built ? Component.translatable("ui.riftwalk.room.summary", n, live, this.bays.size() - n)
         : Component.translatable("ui.riftwalk.room.unbuilt"));
   }

   /** Empty hand on a port (sneaking: twice to take the bay's machine out). */
   public void usePort(ServerPlayer player, BlockPos p, boolean sneak) {
      Bay b = this.bayAtPort(p);
      if (b == null) {
         TimeBubble.bar(player, Component.translatable("ui.riftwalk.room.port_room"));
         return;
      }
      if (b.free()) {
         if (this.tPick(player, b, sneak)) {
            return;
         }
         TimeBubble.bar(player, b.station.isEmpty() ? Component.translatable("ui.riftwalk.room.port_free")
            : Component.translatable(b.hold ? "ui.riftwalk.room.station_held" : "ui.riftwalk.room.station_waiting", b.station.toUpperCase(java.util.Locale.ROOT)));
         return;
      }
      if (sneak && this.level instanceof ServerLevel sl) {
         if (p.equals(this.armedPort) && sl.getGameTime() - this.armedAt < 60L) {
            String t = b.title;
            this.release(sl, b);
            this.armedPort = null;
            sl.playSound(null, p, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.BLOCKS, 0.8F, 0.7F);
            TimeBubble.bar(player, Component.translatable("ui.riftwalk.room.released", t));
         } else {
            this.armedPort = p.immutable();
            this.armedAt = sl.getGameTime();
            TimeBubble.bar(player, Component.translatable("ui.riftwalk.room.release_confirm", b.title));
         }
         return;
      }
      String where = this.where(b);
      TimeBubble.bar(player, Component.translatable(b.cable && !b.connected ? "ui.riftwalk.room.port_cut" : (b.live ? "ui.riftwalk.room.port_live" : "ui.riftwalk.room.port_silent"),
         b.title, where));
   }

   private String where(Bay b) {
      if (b.machine == null || b.dim == null) {
         return "";
      }
      if (this.level != null && b.dim.equals(this.level.dimension())) {
         return (int)Math.sqrt(b.machine.distSqr(this.worldPosition)) + " m";
      }
      return b.dim.location().getPath();
   }

   /** The core of the room a port belongs to (if that room is loaded), or null. */
   @Nullable
   public static ControlRoomCoreBlockEntity forPort(Level l, BlockPos p) {
      BlockPos c = PORTS.get(GlobalPos.of(l.dimension(), p));
      return c != null && l.isLoaded(c) && l.getBlockEntity(c) instanceof ControlRoomCoreBlockEntity be ? be : null;
   }

   // ---- tick
   public static void serverTick(Level l, BlockPos p, BlockState s, ControlRoomCoreBlockEntity be) {
      if (!(l instanceof ServerLevel sl) || !be.built) {
         return;
      }
      long now = sl.getGameTime();
      if (now % 20L == 7L) {
         for (BlockPos q : be.ports()) {
            PORTS.put(GlobalPos.of(sl.dimension(), q), p);
         }
      }
      if (now % 40L == 11L) {
         be.lookAlongCables(sl);
      }
      if (now % 100L == 37L && be.layout >= 2) {
         be.tScan(sl);
      }
      if (now % 20L == 17L && be.designed()) {
         be.tWall(sl);
      }
      if (now % 20L == 13L) {
         be.master(sl, now % 100L == 13L);
      }
      if (now % 4L == 1L) {
         be.links(sl, now % 20L == 1L);
         be.gateSelectors(sl, now % 20L == 1L);
         be.emergencyPanel(sl);
      }
      boolean anyChange = false;
      for (Bay b : be.bays) {
         boolean was = b.live;
         if (b.free()) {
            b.live = false;
            continue;
         }
         if (b.cable && !b.connected) {
            be.unrelay(sl, b);
            b.live = false;
         } else {
            ServerLevel ml = sl.getServer().getLevel(b.dim);
            b.live = false;
            if (ml != null) {
               be.holdChunk(ml, b);
               if (ml.isLoaded(b.machine) && ml.getBlockEntity(b.machine) instanceof LinkHost h && h.linkAlive()) {
                  CreateHook.relay(sl, be.port(b), ml, h, b.kind);
                  b.live = true;
               } else {
                  CreateHook.unrelay(sl, be.port(b));
               }
            }
         }
         if (was != b.live) {
            anyChange = true;
         }
         if (now % 10L == 0L && be.layout >= 2) {
            be.tBayLight(sl, b);
         }
         if (now % 10L == 0L) {
            BlockPos pp = be.port(b);
            BlockState ps = sl.getBlockState(pp);
            if (ps.is(ModBlocks.ROOM_PORT.get()) && ps.getValue(RoomPortBlock.LIT) != b.live) {
               sl.setBlock(pp, ps.setValue(RoomPortBlock.LIT, b.live), 3);
            }
         }
      }
      boolean lit = be.bays.stream().anyMatch(b -> b.live);
      if (s.getValue(ControlRoomCoreBlock.LIT) != lit && now % 10L == 0L) {
         sl.setBlock(p, s.setValue(ControlRoomCoreBlock.LIT, lit), 3);
      }
      if (anyChange) {
         be.changed();
      }
   }

   /**
    * Every two seconds: walk the Rift Cable from every port (2048 lengths at most) and note every machine a length
    * touches. A cabled machine without a bay gets one; a bay linked by cable is connected while its machine is cabled.
    */
   private void lookAlongCables(ServerLevel l) {
      Set<BlockPos> seen = new HashSet<>();
      ArrayDeque<BlockPos> todo = new ArrayDeque<>();
      Set<BlockPos> ports = new HashSet<>(this.ports());
      for (BlockPos q : ports) {
         for (Direction d : Direction.values()) {
            BlockPos n = q.relative(d);
            if (l.isLoaded(n) && l.getBlockState(n).is(ModBlocks.RIFT_CABLE.get()) && seen.add(n)) {
               todo.add(n);
            }
         }
      }
      Map<BlockPos, String> found = new HashMap<>();
      while (!todo.isEmpty() && seen.size() <= 2048) {
         BlockPos c = todo.poll();
         for (Direction d : Direction.values()) {
            BlockPos n = c.relative(d);
            if (!l.isLoaded(n) || ports.contains(n)) {
               continue;
            }
            BlockState ns = l.getBlockState(n);
            if (ns.is(ModBlocks.RIFT_CABLE.get())) {
               if (seen.add(n)) {
                  todo.add(n);
               }
            } else if (!ModelBody.air(ns)) {             // 0.3.7.16: a cable that passes a machine's body is not plugged into it
               RiftLinkEvents.Machine m = RiftLinkEvents.machineAt(l, n);
               if (m != null) {
                  found.putIfAbsent(m.pos().immutable(), m.kind());
               }
            }
         }
      }
      this.cabled = found.keySet();
      for (Bay b : this.bays) {
         if (!b.free() && b.cable) {
            boolean c = l.dimension().equals(b.dim) && found.containsKey(b.machine);
            if (c != b.connected) {
               b.connected = c;
               this.changed();
            }
         }
      }
      for (Map.Entry<BlockPos, String> e : found.entrySet()) {
         if (this.bayOf(e.getKey(), l.dimension()) == null) {
            // a new machine on the cable: a bay for it (a blocked room says so, every ten seconds at most)
            boolean quiet = l.getGameTime() - this.blockedSaidAt < 200L;
            Give g = this.give(l, l.dimension(), e.getKey(), e.getValue(), true, null);
            if (g == Give.BLOCKED && !quiet) {
               this.blockedSaidAt = l.getGameTime();
            }
         }
      }
   }

   public boolean cabledTo(BlockPos machine) {
      return this.cabled.contains(machine);
   }

   private void holdChunk(ServerLevel ml, Bay b) {
      long chunk = ChunkPos.asLong(b.machine);
      if (chunk == b.ticketChunk && ml.dimension().equals(b.ticketDim)) {
         return;
      }
      this.dropTicket(b);
      ChunkPos cp = new ChunkPos(b.machine);
      RiftRelayBlockEntity.TICKETS.forceChunk(ml, this.port(b), cp.x, cp.z, true, true);
      b.ticketChunk = chunk;
      b.ticketDim = ml.dimension();
   }

   private void dropTicket(Bay b) {
      if (b.ticketDim != null && b.ticketChunk != Long.MIN_VALUE && this.level != null && this.level.getServer() != null) {
         ServerLevel tl = this.level.getServer().getLevel(b.ticketDim);
         if (tl != null) {
            ChunkPos cp = new ChunkPos(b.ticketChunk);
            RiftRelayBlockEntity.TICKETS.forceChunk(tl, this.port(b), cp.x, cp.z, false, true);
         }
      }
      b.ticketDim = null;
      b.ticketChunk = Long.MIN_VALUE;
   }

   private void unrelay(ServerLevel l, Bay b) {
      CreateHook.unrelay(l, this.port(b));
      this.dropTicket(b);
   }

   /** The core is broken: every bay's link let go (the room and its consoles stay). */
   public void releaseAll(ServerLevel l) {
      for (Bay b : this.bays) {
         this.unrelay(l, b);
      }
      for (BlockPos q : this.ports()) {
         PORTS.remove(GlobalPos.of(l.dimension(), q));
      }
   }

   @Override
   public void setRemoved() {
      if (this.level instanceof ServerLevel sl) {
         for (Bay b : this.bays) {
            CreateHook.unrelay(sl, this.port(b));
         }
      }
      super.setRemoved();
   }

   // ---- the start-up test's hooks
   public void testBind(String spec) {
      // "kind@x,y,z" in this dimension; "cable:..." as if by cable
      if (!(this.level instanceof ServerLevel sl)) {
         return;
      }
      boolean cable = spec.startsWith("cable:");
      String s = cable ? spec.substring(6) : spec;
      int at = s.indexOf('@');
      String[] c = s.substring(at + 1).split(",");
      Give g = this.give(sl, sl.dimension(), new BlockPos(Integer.parseInt(c[0].trim()), Integer.parseInt(c[1].trim()), Integer.parseInt(c[2].trim())), s.substring(0, at), cable, null);
      RiftWalkMod.LOGGER.info("Rift Walk: test room bind {}: {}", spec, g);
   }

   public void testRelease(int i) {
      if (this.level instanceof ServerLevel sl && i >= 0 && i < this.bays.size()) {
         this.release(sl, this.bays.get(i));
      }
   }

   // ---- saving and the client
   private void changed() {
      this.setChanged();
      if (this.level != null && !this.level.isClientSide) {
         this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
      }
   }

   @Override
   protected void saveAdditional(CompoundTag t, Provider r) {
      super.saveAdditional(t, r);
      t.putString("Facing", this.facing.getSerializedName());
      t.putBoolean("Built", this.built);
      if (this.placedFacing != null) {
         t.putString("PlacedFacing", this.placedFacing.getName());
      }
      t.putInt("EndX", this.endX);
      t.putInt("Layout", this.layout);
      t.putBoolean("RoomAlarm", this.roomAlarm);
      t.putInt("Rows", this.rows);
      t.putInt("Width", this.width);
      t.putLongArray("Screens", this.screens.stream().mapToLong(BlockPos::asLong).toArray());
      ListTag l = new ListTag();
      for (Bay b : this.bays) {
         CompoundTag e = new CompoundTag();
         e.putInt("Start", b.start);
         e.putInt("Width", b.width);
         e.putInt("Row", b.row);
         e.putString("Station", b.station);
         e.putBoolean("Hold", b.hold);
         e.putBoolean("Alarm", b.alarm);
         e.putBoolean("Run", b.run);
         e.putString("L0", b.line0);
         e.putString("L1", b.line1);
         if (b.machine != null && b.dim != null) {
            e.putLong("Machine", b.machine.asLong());
            e.putString("Dim", b.dim.location().toString());
            e.putString("Kind", b.kind);
            e.putBoolean("Cable", b.cable);
            e.putString("Title", b.title);
            e.putBoolean("Live", b.live);
            e.putBoolean("Connected", b.connected);
         }
         l.add(e);
      }
      t.put("Bays", l);
   }

   @Override
   protected void loadAdditional(CompoundTag t, Provider r) {
      super.loadAdditional(t, r);
      Direction f = Direction.byName(t.getString("Facing"));
      this.facing = f != null && f.getAxis().isHorizontal() ? f : Direction.NORTH;
      this.built = t.getBoolean("Built");
      this.placedFacing = t.contains("PlacedFacing") ? Direction.byName(t.getString("PlacedFacing")) : null;
      this.endX = t.contains("EndX") ? t.getInt("EndX") : ENTRY_END;
      // 3.4: a room saved before 3.4 has no layout: it is a 3.2 hall and stays one
      this.layout = t.contains("Layout") ? t.getInt("Layout") : (this.built ? 1 : 3);
      this.rows = t.getInt("Rows");
      this.roomAlarm = t.getBoolean("RoomAlarm");
      this.width = t.contains("Width") ? t.getInt("Width") : T_W0;
      this.screens.clear();
      for (long v : t.getLongArray("Screens")) {
         this.screens.add(BlockPos.of(v));
      }
      Map<Integer, Bay> old = new HashMap<>();
      for (Bay b : this.bays) {
         old.put(b.row * 1000 + b.start, b);
      }
      this.bays.clear();
      for (Tag e0 : t.getList("Bays", 10)) {
         CompoundTag e = (CompoundTag)e0;
         Bay b = old.getOrDefault(e.getInt("Row") * 1000 + e.getInt("Start"), new Bay());
         b.start = e.getInt("Start");
         b.width = e.getInt("Width");
         b.row = e.getInt("Row");
         b.station = e.getString("Station");
         b.hold = e.getBoolean("Hold");
         b.alarm = e.getBoolean("Alarm");
         b.run = e.getBoolean("Run");
         b.line0 = e.getString("L0");
         b.line1 = e.getString("L1");
         if (e.contains("Machine")) {
            b.machine = BlockPos.of(e.getLong("Machine"));
            b.dim = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(e.getString("Dim")));
            b.kind = e.getString("Kind");
            b.cable = e.getBoolean("Cable");
            b.title = e.getString("Title");
            if (this.level == null || this.level.isClientSide) {
               b.live = e.getBoolean("Live");
               b.connected = e.getBoolean("Connected");
            }
         } else {
            b.machine = null;
            b.dim = null;
            b.kind = b.station;
         }
         this.bays.add(b);
      }
      if (t.contains("TestBuild") && this.level instanceof ServerLevel sl) {
         Direction tf = Direction.byName(t.getString("TestBuild"));
         BlockPos in = this.buildEntrance(sl, tf != null && tf.getAxis().isHorizontal() ? tf : Direction.NORTH);
         RiftWalkMod.LOGGER.info("Rift Walk: test room build: {}", in == null ? "built" : "blocked at " + in.toShortString());
      }
      // 0.3.7.1: the core placed by a player (no player in the test: the facing is given)
      if (t.contains("TestPlace") && this.level instanceof ServerLevel tpl) {
         Direction tf = Direction.byName(t.getString("TestPlace"));
         this.setPlacedFacing(tf != null ? tf : Direction.NORTH);
         this.placeRoom(tpl, null);
      }
      if (t.contains("TestBind")) {
         this.testBind(t.getString("TestBind"));
      }
      // 3.5.2: the STATIONS console's buttons, for the start-up test (a pressed button can't be set from a command)
      if (t.contains("TestPick") && this.level instanceof ServerLevel tps && !this.bays.isEmpty()) {
         this.sel = Math.floorMod(t.getInt("TestPick"), this.bays.size());
      }
      if (t.contains("TestCycle") && this.level instanceof ServerLevel tcs && !this.bays.isEmpty()) {
         this.cycle(tcs, this.bays.get(Math.floorMod(this.sel, this.bays.size())));
      }
      if (t.contains("TestUnlink") && this.level instanceof ServerLevel tus && !this.bays.isEmpty()) {
         Bay tb = this.bays.get(Math.floorMod(this.sel, this.bays.size()));
         if (!tb.free()) {
            this.release(tus, tb);
            tb.hold = true;
            RiftWalkMod.LOGGER.info("Rift Walk: control room at {} unlinked station {} (test)", this.worldPosition.toShortString(), this.sel);
         }
      }
      // 3.5.1's tie test: a part set one way on one console and the other way on another, in the same tick
      if (t.contains("TestTie") && this.level instanceof ServerLevel tts) {
         CompoundTag tie = t.getCompound("TestTie");
         java.util.UUID tid = ControllingConsoles.id(tie.getString("D"), tie.getString("K"));
         ConsoleSync.setSignalOf(tts, BlockPos.of(tie.getLong("L")), tid, tie.getInt("LV"));
         ConsoleSync.setSignalOf(tts, BlockPos.of(tie.getLong("R")), tid, tie.getInt("RV"));
      }
      if (t.contains("TestEmergency") && this.level instanceof ServerLevel tes) {
         int v = t.getInt("TestEmergency");
         this.emergency(tes, v > 0, v > 0);
      }
      if (t.contains("TestRelease")) {
         this.testRelease(t.getInt("TestRelease"));
      }
   }

   @Override
   public CompoundTag getUpdateTag(Provider r) {
      return this.saveWithoutMetadata(r);
   }

   @Nullable
   @Override
   public Packet<ClientGamePacketListener> getUpdatePacket() {
      return ClientboundBlockEntityDataPacket.create(this);
   }

   // ---- 3.5.2 (owner: a LOCAL / REMOTE key "on the control room area", "One master key"): the supervisor's master key,
   // on its own console beside the core. ON (REMOTE, as built): the room's consoles run the machines. OFF (LOCAL):
   // every console copy in the room has its controls cut off (RemoteConsoles.setLock) and follows the machines' own
   // consoles; its lamps and screens keep showing
   private Boolean remote;

   private BlockPos masterSpot() {
      return this.layout >= 2 ? this.tat(4, 2, 2) : this.at(4, 2, 4);
   }

   /** The console positions of a bay (its copies), whichever layout. */
   private List<BlockPos> consoleSpots(Bay b) {
      List<BlockPos> out = new ArrayList<>();
      if (b.free()) {
         return out;
      }
      int n = RemoteConsoles.designs(b.kind).size();
      for (int i = 0; i < n; i++) {
         out.add(this.layout >= 2 ? this.tat(b.start + 1 + i, tFloorRow(b.row) + 2, tLine(b.row)) : this.at(b.start + (b.width - n) / 2 + i, 2, BACK - 1));
      }
      return out;
   }

   private void master(ServerLevel l, boolean sweep) {
      if (ControllingConsoles.addon() == null) {
         return;
      }
      BlockPos m = this.masterSpot();
      if (!l.isLoaded(m)) {
         return;
      }
      if (!this.ownConsole(l, m, "room_master")) {
         return;
      }
      Integer k = ConsoleSync.signalOf(l, m, ControllingConsoles.id("room_master", "remote"));
      if (k == null) {
         return;
      }
      boolean rem = k > 0;
      boolean changed = this.remote != null && this.remote != rem;
      if (this.remote == null || changed || sweep) {
         this.remote = rem;
         for (Bay b : this.bays) {
            for (BlockPos p : this.consoleSpots(b)) {
               if (l.isLoaded(p)) {
                  RemoteConsoles.setLock(l, p, !rem);
               }
            }
         }
         if (changed) {
            RiftWalkMod.LOGGER.info("Rift Walk: control room at {} master key {}", this.worldPosition.toShortString(), rem ? "REMOTE" : "LOCAL");
            this.say(l, null, Component.translatable(rem ? "ui.riftwalk.room.remote" : "ui.riftwalk.room.local"));
         }
      }
   }

   // ---- what the renderer draws: a cable for each bay linked by shard
   /** For the renderer: a drawn cable from a bay's port. target null: up to the roof uplink. */
   public record Drawn(BlockPos port, Direction out, @Nullable BlockPos target, boolean live) {
   }

   public List<Drawn> drawn() {
      List<Drawn> out = new ArrayList<>();
      // 3.5.2 (owner: "switch to wireless connection ... there isn't cables"): nothing is drawn any more; a room links
      // wirelessly. (Rift Cable laid by hand still links as before.)
      if (this.level == null || WIRELESS) {
         return out;
      }
      for (Bay b : this.bays) {
         if (b.free() || b.cable) {
            continue;
         }
         boolean near = this.level.dimension().equals(b.dim) && b.machine.distSqr(this.worldPosition) < 160 * 160;
         // 3.4: in a tiered room, from the port in the left wall at the bay's row
         Drawn d = this.layout >= 2 ? new Drawn(this.tat(0, tFloorRow(b.row) + 1, 5 + 4 * b.row), this.right().getOpposite(), near ? b.machine : null, b.live)
            : new Drawn(this.port(b), this.facing, near ? b.machine : null, b.live);
         // 3.5.2 (owner: "cables are floating ... in the older control room, even if I break the blocks"): a cable is
         // drawn only from a port that is still there, and only to a machine that is still there
         if (!this.level.getBlockState(d.port()).is(ModBlocks.ROOM_PORT.get())) {
            continue;
         }
         if (d.target() != null && this.level.isLoaded(d.target()) && this.level.getBlockEntity(d.target()) == null) {
            continue;
         }
         out.add(d);
      }
      return out;
   }

   public AABB renderBox() {
      return AABB.INFINITE;
   }
}
