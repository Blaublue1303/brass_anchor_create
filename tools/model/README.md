# Modell- und Textur-Werkzeuge

Mit diesen Skripten wurden Modell, Texturen, Logo und Vorschaubilder des Messing-Ankers erzeugt
(mit KI-Unterstützung, Claude von Anthropic). Python 3 mit Pillow und NumPy.

```
cd tools/model
# Create- und Vanilla-Texturen fuer die Vorschau holen
for f in brass_casing axis axis_top; do curl -so create_$f.png https://raw.githubusercontent.com/Creators-of-Create/Create/mc1.21.1/dev/src/main/resources/assets/create/textures/block/$f.png; done
curl -so chain.png https://raw.githubusercontent.com/InventivetalentDev/minecraft-assets/1.21.1/assets/minecraft/textures/block/chain.png
python3 textures.py tex && python3 items.py   # Texturen nach tex/
python3 model.py models                       # Blockmodelle nach models/
python3 preview.py && python3 gif.py && python3 logos.py
python3 items3d.py models                     # 3D-Item Sperrklinken-Mechanismus (+ tex/item/ratchet_face.png)
```

- `model.py`: Teile der Ankerwinde. `static_parts` = Blockmodell (aktiv/aus), `drum_parts` = drehende Trommel,
  die im Spiel der `BrassAnchorRenderer` zeichnet. Das Item-Modell ist beides zusammen.
- `render.py`: kleiner Software-Renderer fuer Blockmodelle (nur fuer Vorschaubilder).

Die erzeugten Dateien danach nach `src/main/resources/assets/brassanchor/` kopieren
(`brass_anchor_full.json` wird zu `models/item/brass_anchor.json`).

`chart.py` baut Modell und Texturen des Karten-Ankers (Vermessungstisch) direkt nach `src/main/resources`.
