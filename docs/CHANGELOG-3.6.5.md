# Rift Walk 3.6.5

## Fixes

- The Destabilizer now links to its control room station when it stands near a Generator.
  - Rift Walk looks for a Generator up to 16 blocks around a block, and it did that before checking the block itself, so a Destabilizer (or Spire) close to a Generator was taken for the Generator.
  - A machine's own block now counts as that machine first.
- The Generator's desk (CONTROL, STATUS, START-UP) is back on the platform's edge, facing the way it did before 3.5.1, over the model's desk.
  - 3.5.1 had moved it one block in and turned it round, which left it floating over invisible blocks.
  - The spots it used are cleared when the Generator next refreshes its consoles.
- The Spire's outside desk lever and emergency stop face the way they did before 3.5.1 again.
- The Spire's throttle no longer sticks at full from a control room.
  - With Create: Control Extras, the throttle is a telegraph. The Spire's console and the room's copy were not kept in step, so both sent on the throttle channel and the higher setting always won.
  - The telegraph and the Extras selector knob are now kept in step like the switches. The machine's own console wins.
