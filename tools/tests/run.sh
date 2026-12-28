#!/usr/bin/env bash
# Checks the colour maths and the node connections, and runs the app's own shaders. Needs kotlinc, Java, Node with playwright, and Google Chrome (CHROME=path if it is elsewhere).
set -e; cd "$(dirname "$0")/../.."; K="${KOTLIN_HOME:-/opt/kotlinc}/bin/kotlinc"; S=app/src/main/java/com/gradeit; O="${TMPDIR:-/tmp}/gradeit-tests"; mkdir -p "$O"
"$K" -nowarn $S/colour/Transform.kt $S/engine/Params.kt tools/tests/ColourTests.kt -include-runtime -d "$O/tests.jar"
java -jar "$O/tests.jar" "$O/tables.json"
[ -f "$O/json.jar" ] || curl -sfL -o "$O/json.jar" https://repo1.maven.org/maven2/org/json/json/20240303/json-20240303.jar   # Android has it built in
"$K" -nowarn -cp "$O/json.jar" $S/colour/Transform.kt $S/engine/Params.kt $S/engine/Grade.kt $S/engine/Graph.kt tools/tests/GraphTests.kt -include-runtime -d "$O/graph.jar"
java -cp "$O/graph.jar:$O/json.jar" GraphTestsKt
python3 - "$O/test.png" <<'P'
# A test picture without any library: a colour ramp, greys and saturated patches.
import sys, zlib, struct, colorsys
w, h = 384, 256; rows = b''
for y in range(h):
    r = bytearray([0])
    for x in range(w):
        if y < 128: c = colorsys.hsv_to_rgb(x / w, y / 128, .95)
        elif y < 192: c = (x / (w - 1),) * 3
        else: c = colorsys.hsv_to_rgb((x // 32) / 12, .7, .2 + .8 * ((y - 192) // 16) / 3)
        r += bytes(int(v * 255 + .5) for v in c)
    rows += bytes(r)
def ch(t, d): return struct.pack('>I', len(d)) + t + d + struct.pack('>I', zlib.crc32(t + d))
open(sys.argv[1], 'wb').write(b'\x89PNG\r\n\x1a\n' + ch(b'IHDR', struct.pack('>IIBBBBB', w, h, 8, 2, 0, 0, 0)) + ch(b'IDAT', zlib.compress(rows)) + ch(b'IEND', b''))
P
NODE_PATH="${NODE_PATH:-$(npm root -g)}" node tools/tests/shaders.mjs "$O/tables.json" "$O/test.png" "$O/out"
