# sf_sniffer_amulet (Sniffer Amulet) — MC 1.21.1 Fabric + NeoForge

Amuleto reutilizable para guardar un sniffer (adulto o cría) con TODOS sus datos (`Entity.save`: nombre, vida, edad,
cooldown de cría, etiquetas, datos de otros mods como `cardinal_components` o adjuntos de NeoForge) y soltarlo
en otro sitio. El amuleto vuelve a quedar vacío (no se gasta).

## Uso
- Clic derecho a un sniffer con el amuleto vacío → se guarda (correa soltada, jinetes fuera).
- Clic derecho a un bloque con el amuleto lleno → aparece encima (o en el bloque si es reemplazable, p. ej. hierba
  alta/agua). Si no cabe, busca el hueco libre más cercano (hasta 4 bloques arriba y 4 de radio). Si no hay sitio, no suelta.
- Si otro mod no deja aparecer sniffers (Mobs Be Gone en Cobbleverse), el amuleto sigue lleno y avisa (`msg.blocked`).

## Receta (cambiable/quitable por datapack: `data/sf_sniffer_amulet/recipe/sniffer_amulet.json`)
```
 _ S _      S = cuerda
 T E P      T = semillas de antorcha, E = esmeralda, P = vaina de jarra
 _ M _      M = bloque de musgo
```

## Config `config/sf_sniffer_amulet.json`
ownerOnlyRelease (true), indestructible (true), allowCaptureOthers (false), allowCaptureBabies (true), cooldownTicks (40).

## Datos guardados
`minecraft:custom_data` → `sf_sniffer_amulet: {Entity, Owner, OwnerName, Name, Baby, Health, MaxHealth}`;
`custom_model_data 1` = textura de lleno.

## Pruebas
Autoprueba (solo desarrollo, no va en el jar): `./gradlew runServer -Pselftest=true` en `fabric/` o `neoforge/`
(necesita `run/eula.txt`). 12 casos; busca `SFSNIFFER SELFTEST` en el log. Las parcelas de prueba están dentro de
los chunks de spawn: fuera de ellos una entidad recién añadida no se encuentra por UUID.
Para probar en un servidor real: compilar con `-Pselftest=true` y arrancar con `-Dsfsniffer.selftest=true`
(¡restaurar `mod_version` después: ese build también lo sube!).

## Cobbleverse
Cobbleverse trae Mobs Be Gone con `minecraft:sniffer` en `config/mobsbegone-blacklist.json`: ahí NO existen sniffers
(probado: bloquea cualquier `addFreshEntity` de sniffer, también los creados por código). Para usar el amuleto hay que quitar esa línea en el servidor.

## 1.20.1 (Fabric + Forge) — carpeta `1.20.1/`
Proyecto Architectury aparte (common + fabric + forge), añadido 2026-12-03. Mismo comportamiento, config, textos y receta.
Diferencias con 1.21.1: los datos van en la NBT del objeto (`sf_sniffer_amulet: {...}` + `CustomModelData: 1`), la rareza
sale de `getRarity`, la correa se suelta con `Mob.dropLeash`, receta/logro en `recipes/` y `advancements/`.
- `cd 1.20.1 && ./gradlew build` → jars `sf_sniffer_amulet-{fabric,forge}-1.20.1-<v>.jar` (sube mod_version; `-Pselftest` no la sube).
- Autoprueba: `./gradlew :fabric:runServer -Pselftest` o `:forge:runServer -Pselftest` (necesita `fabric|forge/run/eula.txt`).
- En servidor real: jar compilado con `-Pselftest` + `-Dsfsniffer.selftest=true`. Probado 2026-12-03: 12/12 en dev y en
  servidores reales de Fabric 1.20.1 (loader 0.19.3, Fabric API 0.92.12) y Forge 47.4.29, mixins incluidos.
Jars de las 4 versiones en `App/dist/sf_sniffer_amulet/`.
