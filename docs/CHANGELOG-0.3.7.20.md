# Rift Walk 0.3.7.20: changes since 0.3.7.19

- Rift Generator, while charging to open: the spiral wisps at the head wound round an upright line and rose. They
  now wind round the beam's own line, from behind the head out past it. (Changed in code; not yet seen clearly in a
  game client: the owner should look.)

## Testing

- New `tools/restart_test.py`: builds the Destabilizer, Generator, Spire and Loom, leaves the Destabilizer running,
  stops the server, starts it on the same world, and checks every machine is still formed, kept its power, stands the
  same body blocks, the Destabilizer is still running, and the Generator can still open a rift. 18 of 18 on 0.3.7.20.
  The Rift Gate is not in it yet.
