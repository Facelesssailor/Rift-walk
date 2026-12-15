# Rift Walk 3.3.0

## New

- Every machine has an alarm board, mounted upright on top of its desk like the vertical board over a power-station console. All of the machine's alarm windows are there, plus a FIRST OUT screen that names the alarm that came on first, so you can see what started a chain of faults.
- The Lance has a safety board above its console with the arming key, the code lock, the ARMED light and its fault window.
- Emergency panels have a SILENCE button. It stops the alarm horn; the alarm windows keep flashing until you acknowledge them. A new fault sounds the horn again.
- Panel lights follow the industrial colour code: green for ready and running, yellow while something changes, white for information, red for danger, blue where you need to act.
- The Generator and Spire breaker panels show the breaker's position with a red CLOSED and a green OPEN light.
- The Generator's status console shows the process as a flow line: POWER, COILS, FIELD, RIFT, each lit as that stage comes up.
- Control room bays get the new boards too.

## Changes

- Rift Gates are quieter and heard about half as far. Set `gateVolume` in the server config (0 to 2, default 0.5) to taste.
