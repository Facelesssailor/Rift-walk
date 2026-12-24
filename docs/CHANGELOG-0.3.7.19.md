# Rift Walk 0.3.7.19: changes since 0.3.7.17

## Fixes

- Chrono Loom Ponder: the last caption showed as "Format error: ...". The game reads a lone % in any text as a
  format mark; the caption said "85%" and "100%". It now says "85 percent" and "100 percent".
- Rift Spire screen: the same fault in the help page about strain ("At 100% it overloads").
- Field Manual: text ran off the bottom of five pages (Remote Control and the Destabilizer floor plan in the
  Destabilizer entry, Lights & Controls in the Generator and Spire entries, Overload and Under the Tear in the Spire
  entry). The long pages are split in two and the floor plan's note is shorter. Every page was looked at in a game
  client afterwards.

## For server operators

- `/riftwalk link <pos>` lists a machine's link inputs and outputs; `/riftwalk link <pos> <input> <0-15>` sets one,
  as a wired desk would. Operator level 2. (Added in 0.3.7.18, which was never released.)

## Testing

- The test run now takes the Rift Generator through its whole run-up with its body standing: Destabilizer field,
  pumps, pre-charge, target, rift open.
- The static check now fails on any text with a lone %.
- `tools/clientlab/pages.sh` photographs every Field Manual page and the Loom Ponder's last captions.
