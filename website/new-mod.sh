#!/bin/sh
# Makes a new Silica mod:  sh new-mod.sh my-mod
# Then:                    cd my-mod && sh build.sh install
set -eu
id=$(printf '%s' "${1:?usage: sh new-mod.sh my-mod}" | tr 'A-Z ' 'a-z-' | tr -cd 'a-z0-9-')
[ -n "$id" ] || { echo "Use letters in the name." >&2; exit 1; }
[ ! -e "$id" ] || { echo "$id already exists." >&2; exit 1; }
class=$(printf '%s' "$id" | awk -F- '{ for (i = 1; i <= NF; i++) printf "%s%s", toupper(substr($i,1,1)), substr($i,2) }')
case $class in [0-9]*) class="Mod$class" ;; esac
mkdir -p "$id/src"

cat > "$id/silica.mod.properties" <<EOF
id=$id
name=$class
version=1.0
author=$(id -un)
description=What it does, in one line.
main=$class
api=1
EOF

cat > "$id/src/$class.java" <<EOF
import dev.betavk.api.Silica;
import dev.betavk.api.SilicaMod;

public final class $class implements SilicaMod {
    @Override public void onLoad(Silica silica) {
        silica.onHud(hud -> {
            var p = silica.player();
            if (p != null) hud.text((int) Math.floor(p.x()) + " " + (int) p.y() + " " + (int) Math.floor(p.z()), 4, 14, 0xFFFFFF);
        });
        silica.onCommand("hello", words -> silica.message("Hello from $class!"));
    }
}
EOF

cat > "$id/build.sh" <<'EOF'
#!/bin/sh
# Builds the mod's jar. "sh build.sh install" also copies it into Silica's mods folder.
set -eu
cd "$(dirname "$0")"
support="$HOME/Library/Application Support/Silica"
api=${SILICA_JAR:-}
for f in "$support"/hotfix-stage/lib/hooks.jar /Applications/Silica.app/Contents/Resources/stage/lib/hooks.jar; do
    [ -n "$api" ] || { [ -f "$f" ] && api=$f; }
done
[ -f "$api" ] || { echo "Cannot find Silica's hooks.jar. Install Silica, or set SILICA_JAR=/path/to/hooks.jar" >&2; exit 1; }
javac=javac
for j in "$support"/jdk/*/Contents/Home/bin/javac "$support"/jdk/Contents/Home/bin/javac; do [ -x "$j" ] && javac=$j; done
jar_tool=${javac%javac}jar
name=$(basename "$PWD")
rm -rf out && mkdir -p out/classes
"$javac" --release 21 -cp "$api" -d out/classes src/*.java
cp silica.mod.properties out/classes/
"$jar_tool" --create --file "out/$name.jar" -C out/classes .
echo "Built out/$name.jar"
if [ "${1:-}" = install ]; then
    mkdir -p "$support/game/silica-mods" && cp "out/$name.jar" "$support/game/silica-mods/"
    echo "Installed. Start the game from Silica."
fi
EOF
echo "Made $id. Next: cd $id && sh build.sh install"
