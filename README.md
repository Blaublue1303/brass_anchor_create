# Create: Brass Anchor

> **KI-Hinweis:** Diese Mod wurde mit Hilfe von KI (Claude von Anthropic) erstellt. Code, Texturen, 3D-Modell, Logo und Texte sind KI-unterstützt entstanden.

Ein sparsamer Chunk-Loader für **Minecraft 1.21.1, NeoForge, Create 6.0.x** (ab 6.0.0), mit optionaler Unterstützung für **Sable** (jede Version ab 1.0) (Physik-Schiffe, z. B. Create: Aeronautics).

## Was er kann

- **Ein Block, der Chunks wirklich am Leben hält.** Die Chunks laufen im Simulationsbereich: Create-Maschinen, Öfen, Pflanzen (Zufalls-Ticks) und **Tiere und andere Entities ticken weiter**, auch wenn kein Spieler in der Nähe ist.
- **Radius per Rechtsklick:** 0 (nur der eigene Chunk) bis `maxRadius` (Standard 2, also 5×5). Schleichen + Rechtsklick zeigt den Status.
- **Redstone schaltet ab:** Liegt ein Signal an, gibt der Anker seine Chunks frei.
- **Create-Contraptions und Züge:** Ein Anker auf einem Lager, Kolben, einer Lore oder einem Zug lädt die Chunks um seine aktuelle Position und wandert mit.
- **Sable-Schiffe:** Ein Anker auf einem Schiff hält das Schiff geladen und lädt die Umgebung im eingestellten Radius. Ab Sable 2.0 nutzt er Sables eigenes Lade-Ticket, dann bleibt das Schiff auch über Neustarts geladen. Ältere Sable-Versionen funktionieren ebenfalls, dort wacht das Schiff nach einem Neustart erst wieder auf, wenn ein Spieler in die Nähe kommt.
- **Create-Brille:** Mit der Engineer's Goggles siehst du Status und Ladebereich.
- **Ladebereich sehen:** Anker ansehen, während du die Goggles trägst oder den Schraubenschlüssel hältst: ein Rahmen zeigt die geladenen Chunks (nicht bei Sable-Schiffen).
- **Komparator:** liest Radius + 1, solange der Anker lädt, sonst 0.
- **Namen:** Im Amboss umbenannte Anker zeigen ihren Namen in Brille, Status und Liste und behalten ihn beim Abbauen.
- **Eigene Anker:** `/brassanchor mine` zeigt jedem Spieler seine Anker.
- **Schraubenschlüssel:** drehen und schleichend abbauen wie bei Create-Blöcken.
- **Admin-Befehl:** `/brassanchor list` zeigt pro Dimension Anker und Chunks, dazu jeden Anker (stehend, auf Schiffen, auf Contraptions) mit Besitzer; mit `list dimension <dim>` oder `list owner <Spieler>` filtern; Klick auf die Koordinaten schlägt einen Teleport-Befehl vor.
- **Limits:** pro Dimension (zählt alle Anker, auch bewegte) und pro Spieler (`maxAnchorsPerPlayer`, Standard aus). Anker über dem Limit warten und starten von selbst.
- **Ponder:** Mit W über dem Anker erklärt eine Szene im Create-Stil, wie er funktioniert.
- **Tests:** `./gradlew runGameTestServer` (läuft im CI).

**Sable-Versionen:** Im CI startet ein Server mit Sable 1.0.6 (Create 6.0.9), 1.2.2, 2.0.0 und 2.0.7 (Create 6.0.10). Sable 1.0.x selbst startet nicht mit Create 6.0.10, und Sable 2.0.x verlangt NeoForge 21.1.228 oder neuer.

## Karten-Anker

Ein zweiter Block für Bereiche, die kein Rechteck sind. Rechtsklick öffnet eine Karte um den Anker: Chunks anklicken oder mit gedrückter Maustaste ziehen, Schließen speichert. Rezept (formlos): Messing-Anker, leere Karte, Kompass.

- Die Karte zeichnet der Client aus den Chunks, die er gerade sieht. Alles andere bleibt leeres Papier, ist aber wählbar.
- Auf Contraptions und Zügen wandert die Form mit (sie dreht sich nicht), dazu immer 3×3 um den Anker.
- Beim Abbauen geht die Auswahl verloren.
- Server-Config: `chartMaxRadius` (Standard 4, Karte mit 9×9) und `chartMaxChunks` (Standard 25).

## Warum er sparsam ist

- Ein stehender Anker hat **keinen Tick**. Er setzt beim Platzieren einmal NeoForge-Tickets (`TicketController`) und entfernt sie beim Abbauen.
- Tickets werden immer **als Differenz** geändert: Nur Chunks, die wirklich dazukommen oder wegfallen, werden angefasst.
- Bewegte Anker setzen Tickets **nur, wenn sie eine Chunk-Grenze überqueren**. Sonst kostet ein Tick einen Vergleich.
- Kein natürliches Mob-Spawning in geladenen Chunks (das macht Minecraft nur in Spielernähe), also kein Mob-Stau.
- Beim Start werden verwaiste Tickets (z. B. nach einem Absturz) automatisch entfernt.

## Gut zu wissen

- Anker auf Contraptions und Zügen laden immer mindestens Radius 1 (3×3), damit der nächste Chunk schon bereit ist, bevor die Contraption ihn erreicht.
- `maxAnchorsPerDimension` zählt stehende Anker, Anker auf Sable-Schiffen und auf Contraptions und Zügen. Ein Anker über dem Limit zeigt „Wartet: Anker-Limit erreicht“ und springt von selbst an, sobald ein anderer Anker abgebaut oder abgeschaltet wird.
- Beim Ändern von `maxRadius` passen sich bestehende Anker beim nächsten Laden der Welt an.

## Aussehen

Der Anker ist eine kleine **Ankerwinde aus Messing**: Gehäuse im Brass-Casing-Stil, darauf eine Kettentrommel mit Sperrrädern auf einer Create-Welle, Sperrklinke und Bremshebel. Solange er Chunks lädt, dreht sich die Trommel langsam. Per Redstone abgeschaltet klappt der Bremshebel nach vorne und die Trommel bleibt stehen. Kein Leuchten, keine Partikel.

Die Vorderseite (Klüse und Hebel) zeigt beim Platzieren zum Spieler. Mit dem **Schraubenschlüssel** lässt er sich drehen, schleichend abbauen.

## Herstellung

Zuerst braucht man einen **Sperrklinken-Mechanismus** (Ratchet Mechanism). Zwei Wege:

1. **Sequenced Assembly** (günstig): Präzisionsmechanismus, dann 2 Durchläufe aus Zahnrad einsetzen (Deployer), Kette einsetzen (Deployer), Pressen.
2. **Mechanical Crafting** (ohne Fließband, teurer), 5×5-Raute: Präzisionsmechanismus in der Mitte, daneben links und rechts je eine Kette und außen ein Zahnrad, darüber und darunter Kette bzw. Eisennugget mit Messingblechen an den Seiten, oben und unten an der Spitze je ein Zahnrad. Das genaue Muster zeigt JEI/EMI.

Daraus dann der Anker, ebenfalls auf zwei Wegen:

1. **Item Application:** Sperrklinken-Mechanismus mit Rechtsklick auf ein Messinggehäuse anwenden (geht auch mit dem Deployer).
2. **Werkbank:**
```
Messingblech   Kette                      Messingblech
Welle          Sperrklinken-Mechanismus   Welle
Messingblech   Messinggehäuse             Messingblech
```

Alle Rezepte erscheinen in JEI/EMI.

## Konfiguration

`serverconfig/brassanchor-server.toml` in der Welt:

| Option | Standard | Bedeutung |
|---|---|---|
| `maxRadius` | 2 | größter Radius (0–8) |
| `defaultRadius` | 1 | Radius frisch platzierter Anker |
| `loadOnContraptions` | true | Anker auf Contraptions und Zügen laden mit |
| `loadOnSableShips` | true | Anker auf Sable-Schiffen laden mit |
| `maxAnchorsPerDimension` | 0 | Limit pro Dimension, 0 = unbegrenzt |
| `maxAnchorsPerPlayer` | 0 | Limit pro Spieler und Dimension, 0 = unbegrenzt |
| `requireOwnerOnline` | false | Anker (stehend, Contraption, Zug) laden nur, solange der Besitzer online ist; Sable-Schiffe sind ausgenommen |
| `offlineGraceMinutes` | 0 | mit `requireOwnerOnline`: so viele Minuten lädt ein Anker nach dem Ausloggen weiter |
| `disabledDimensions` | leer | Dimensionen, in denen Anker nichts laden, z. B. `["minecraft:the_end"]` |
| `ownerOnlyChanges` | false | nur Besitzer und OPs ändern Radius bzw. benutzen den Schraubenschlüssel (Abbauen bleibt möglich) |
| `announceLimitToOwner` | true | Besitzer (wenn online) bekommt eine Hotbar-Meldung, wenn sein Anker wegen eines Limits wartet oder wieder startet |

## Bauen

```
./gradlew build
```
Das Jar liegt danach in `build/libs/`. Benötigt Java 21. Create ist Pflicht, Sable optional.

## Vor dem Release testen

Kurze Checkliste für die Testinstanz:

1. Anker setzen, mit Rechtsklick Radius durchschalten, mit Schleichen + Rechtsklick Status ansehen, mit der Create-Brille anschauen.
2. Weit weggehen (oder `/brassanchor list`): Maschinen laufen weiter, Tiere wachsen, Öfen schmelzen.
3. Redstone-Signal anlegen: Anker geht aus, `/brassanchor list` zeigt ihn nicht mehr.
4. Anker auf einen Zug setzen und weit fahren lassen: Der Zug fährt weiter, auch ohne Spieler in der Nähe.
5. Welt neu laden: Anker und Zug-Anker laden wieder, im Log keine Fehler.
6. Mit Sable/Aeronautics: Anker auf ein Schiff setzen, weggehen, Welt neu laden. Das Schiff bleibt geladen.
7. Ohne Sable starten: Die Mod lädt ohne Fehler.
8. Mit einer alten Sable-Version (1.x) starten: Die Mod lädt, im Log steht „Aeltere Sable-Version (vor 2.0)“, ein Anker auf einem Schiff hält das Schiff geladen, solange der Server läuft.

## Veröffentlichen

Siehe [curseforge/ANLEITUNG.md](curseforge/ANLEITUNG.md). Neue Versionen gehen per Tag `v*` automatisch auf GitHub und CurseForge.
