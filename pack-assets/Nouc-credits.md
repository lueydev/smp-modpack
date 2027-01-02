# NoucSMP 26.4

- [True Ending 1.1.4d](https://modrinth.com/datapack/true-ending/version/MXuwvh7a) by limesplatus. Server-side Fabric packaging for this modpack, using the 26.4 game data with applicable overlays merged and client-only assets omitted. One unreferenced debug function (other/enter_portal) that refers to an absent advancement was omitted for Minecraft 26.4. [License](https://github.com/SpluoSplatus/Vanilla-Refresh/wiki/License).
- [Windows](https://modrinth.com/mod/macaws-windows/version/djETsq5A), [Roofs](https://modrinth.com/mod/macaws-roofs/version/yNXIY14C) and [Furniture](https://modrinth.com/mod/macaws-furniture/version/8Z6HSCVW) by Macaw. Official files downloaded unchanged. The separate Nouc compatibility mod and the Fabric dependency overrides must be installed on both sides.
- [Gone Fishing](https://modrinth.com/mod/gone-fishing/version/t1knAnVv) by Patbox, for the server with Polymer.

## Wizards · NoucSMP 26.4 dev1

Local compatibility changes for Fabric 26.4. Original assets and gameplay data are unchanged. All artwork, sounds and original code remain credited to the upstream authors.

- [Wizards](https://modrinth.com/mod/wizards/version/KQuYpfVP) ([upstream](https://github.com/ZsoltMolnarrr/Wizards), LicenseRef-All-Rights-Reserved)
- [Runes](https://modrinth.com/mod/runes/version/PwSpmtFJ) ([upstream](https://github.com/ZsoltMolnarrr/Runes), LicenseRef-All-Rights-Reserved)
- [Spell Engine](https://modrinth.com/mod/spell-engine/version/kgVsejrW) ([upstream](https://github.com/ZsoltMolnarrr/SpellEngine), GPL-3.0-only)
- [Armor Model API](https://modrinth.com/mod/armor-model-api/version/1smYVF1k) ([upstream](https://github.com/FabricExtras/ArmorModelAPI), MIT)
- [Bundle API](https://modrinth.com/mod/bundle-api/version/mQ3mo5tp) by TheRedBrain (MIT) is bundled inside Runes.

[Compatibility sources](wizards-264-source/src) and [build script](wizards-264-source/rebuild.ps1). Place the four original JARs listed in [inputs.json](wizards-264-source/inputs.json) in a deps folder beside the script. Run ./rebuild.ps1 -Originals ./deps with PowerShell 7, JDK 25 and the Minecraft 26.4 client libraries, then ./verify.ps1. The Spell Engine modifications are provided under [GPL-3.0](https://www.gnu.org/licenses/gpl-3.0.html).

## Construction Wand and ResourcePackCached · NoucSMP 26.4

- [Construction Wand](https://github.com/Theta-Dev/ConstructionWand/releases/tag/1.20.2-2.12) by ThetaDev and the [Fabric adaptation](https://modrinth.com/mod/construction-wand-fabric/version/ACeVGDFX) by JongWasTaken (MIT). The Nouc port adapts rendering, networking, inventories, sounds, menus and Create compatibility, translates the UI and keeps the two-stick costs with spear-compatible recipes. [Port source and build instructions](Construction-Wand-26.4-projeto.zip).
- [ResourcePackCached](https://github.com/Furq07/ResourcePackCached/tree/536e046ab6ac9840aa62a90c52ed16e8b9d59df8) by Furq (GPL-3.0-only). The client-only Nouc port updates the download callback and cache handling. [Corresponding source, license and build instructions](ResourcePackCached-26.4-fonte.zip).
