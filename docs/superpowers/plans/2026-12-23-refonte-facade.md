# Refonte « façade » : plan d'implémentation

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Corriger les bugs de l'audit (0.1.2), moderniser le build et ajouter une CI, puis refaire l'interface comme une extension de la façade du C 338 (0.2.0).

**Architecture:** Toute règle testable sans Android (volume, ordre d'envoi, recherche, chiffres à segments) va dans `protocol`. L'app ne garde que le branchement Android et l'affichage. Le nouvel écran est fait de composants de façade partagés par les dispositions A et B.

**Tech Stack:** Kotlin, Jetpack Compose, Gradle, GitHub Actions ; Robolectric et Roborazzi pour les tests seulement.

**Spec:** `docs/superpowers/specs/2026-12-23-refonte-facade-design.md` (maquette : `2026-12-23-facade-mockup.png`, même dossier).

## Global Constraints

- `minSdk` 26 et `targetSdk` 35 ne changent pas.
- `protocol` reste en Kotlin pur ; aucune nouvelle dépendance d'exécution.
- Tout texte ajouté existe dans `values/strings.xml` et `values-fr/strings.xml`. Exception : les inscriptions de façade, en anglais, `translatable="false"`.
- Volume : plancher −80 dB ; jamais de montée au-dessus de la limite ; confirmation attendue 1,2 s au plus.
- Aucun logo NAD, aucun rouge dans la nouvelle interface. Cibles tactiles d'au moins 48 dp.
- Aucun secret de signature dans le dépôt ni la CI. Pas de tag ni de release : c'est le mainteneur qui publie.
- Branche : `claude/friendly-fermat-vfqfy0`. Messages de commit en anglais, sans nom de modèle hors ligne d'attribution.

## Review Focus

1. **Ampli réglé depuis sa façade pendant un geste dans l'app** : l'affichage finit sur la valeur de l'ampli, au plus tard 1,2 s après le geste (tâche 1).
2. **Coupure pendant que des commandes attendent** : rien n'est rejoué à la reconnexion, donc pas de saut de volume tardif (tâche 2).
3. **Limite abaissée sous le volume en cours** : aucun envoi ni saut ; LIMIT s'allume et descendre part du volume réel (tâches 1 et 9).
4. **Horloge du téléphone reculée** : la vérification des mises à jour ne reste pas bloquée (tâche 4).
5. **Valeurs inattendues de l'ampli** (source inconnue, volume illisible, clé absente) : pas de crash ; source affichée telle quelle, volume `---` (tâches 7 et 9).

## Structure des fichiers

`P` = `protocol/src/main/kotlin/org/openremote/nad/`, `PT` = même chemin sous `src/test`, `A` = `app/src/main/kotlin/org/openremote/nad/`, `AT` = `app/src/test/kotlin/org/openremote/nad/`.

| Fichier | Rôle |
|---|---|
| `P/VolumeControl.kt` (nouveau) | Règle unique de volume et valeur demandée |
| `P/Taper.kt` | Finesse du bouton, plus `KnobTurn` |
| `P/NadClient.kt` | Connexion, file d'envoi ordonnée, arrêt net |
| `P/Search.kt` (nouveau) | Quand chercher, que faire du résultat |
| `P/Segments.kt` (nouveau) | Texte du volume vers segments |
| `A/Language.kt` (nouveau) | Langue de l'app pour l'activité et le service |
| `A/Finish.kt` (remplace `Themes.kt`) | Finitions, couleurs, migration |
| `A/Panel.kt` | Façade, inscription, bouton bombé, voyant |
| `A/Display.kt` | Afficheur, segments, mentions |
| `A/Knob.kt` | Bouton de volume |
| `A/Remote.kt` | Écran principal, dispositions A et B, états |
| `A/Connect.kt` | Écran sans ampli |
| `A/Menu.kt` | MENU |

`A/Ui.kt`, `A/Fancy.kt` et `A/Themes.kt` disparaissent à la tâche 11.

## Préparation de l'environnement

JDK 17 (`apt-get install openjdk-17-jdk-headless`) et SDK Android hors du dépôt (`commandlinetools-linux-17093898_latest.zip` depuis dl.google.com, puis `platforms;android-35` et `build-tools;35.0.0`), `ANDROID_HOME` exporté. Maven Central renvoie parfois des 404 passagers ici : relancer avec `--refresh-dependencies --max-workers=1`, sans modifier les dépôts du projet.

Référence avant tout changement : `./gradlew :protocol:test :app:assembleDebug` réussit.

---

# Partie 1 : correctifs (0.1.2)

### Task 1: Règle unique de volume

**Files:** Create `P/VolumeControl.kt`, `PT/VolumeControlTest.kt` ; Modify `P/Taper.kt`

**Interfaces — Produces:**

```kotlin
const val MIN_DB = -80f
const val MAX_DB = 12f
const val CONFIRM_MS = 1200L

/** Thread-safe. Les fonctions de commande renvoient la valeur à envoyer, ou null s'il ne faut rien envoyer. */
class VolumeControl(limit: Float = MAX_DB, private val now: () -> Long) {
    var limit: Float
    var powerOn: Boolean            // false au départ
    fun onAmpVolume(db: Float?)     // écho ou changement fait sur l'ampli
    fun shown(): Float?             // valeur demandée si elle attend sa confirmation, sinon celle de l'ampli
    fun atLimit(): Boolean          // shown() >= limit
    fun stepBy(delta: Float): Float?
    fun moveTo(target: Float): Float?
    fun reset()                     // changement d'ampli ou déconnexion
}

/** Un geste sur le bouton ; angles en degrés, positifs vers la droite. */
class KnobTurn(start: Float, private val limit: Float) { fun turn(degrees: Float): Float }

fun formatDb(db: Float): String     // "-27.0", toujours avec un point
```

- [ ] **Step 1: Écrire les tests** (horloge factice `t`, ampli allumé, sauf mention)

```kotlin
@Test fun rapidStepsAccumulate() { amp(-30f); assertEquals(-29f, v.stepBy(1f)); assertEquals(-28f, v.stepBy(1f)) }
@Test fun oldEchoDoesNotCancelRequest() { amp(-30f); v.stepBy(1f); v.stepBy(1f); amp(-29f); assertEquals(-28f, v.shown()) }
@Test fun frontPanelWinsAfterTimeout() { amp(-30f); v.stepBy(1f); amp(-40f); t += 1200; assertEquals(-40f, v.shown()) }
@Test fun stopsAtLimit() { v.limit = -20f; amp(-20.5f); assertEquals(-20f, v.stepBy(1f)); amp(-20f); assertNull(v.stepBy(1f)); assertTrue(v.atLimit()) }
@Test fun aboveLimitShowsTruthAndNeverJumps() { v.limit = -20f; amp(-10f); assertEquals(-10f, v.shown()); assertNull(v.stepBy(1f)); assertNull(v.moveTo(0f)); assertEquals(-11f, v.stepBy(-1f)) }
@Test fun floor() { amp(-80f); assertNull(v.stepBy(-1f)) }
@Test fun nothingWhenUnknownOrStandby() { assertNull(v.stepBy(1f)); amp(-30f); v.powerOn = false; assertNull(v.stepBy(1f)); assertNull(v.moveTo(-40f)) }
@Test fun unreadableVolumeIsUnknown() { amp(-30f); v.onAmpVolume(null); assertNull(v.shown()) }
@Test fun knobStartsFromRealValueAboveLimit() { assertEquals(-10f, KnobTurn(-10f, -20f).turn(30f)); assertTrue(KnobTurn(-10f, -20f).turn(-5f) in -11f..-10f) }
@Test fun formatUsesDot() { assertEquals("-27.0", formatDb(-27f)) }
```

- [ ] **Step 2: Vérifier l'échec** : `./gradlew :protocol:test --tests '*VolumeControlTest*'` ne compile pas.
- [ ] **Step 3: Implémenter.** Une demande est confirmée quand l'écho en est à moins de 0,05 dB. `KnobTurn` garde la formule actuelle (`degrees / 270 * (limit - MIN_DB) * volumeGain(v, limit)`), bornée entre `MIN_DB` et `max(limit, start)`.
- [ ] **Step 4: Vérifier** : même commande, tout passe.
- [ ] **Step 5: Commit** `Single volume rule: real value, limit, fast presses`

### Task 2: Client réseau ordonné, qui s'arrête vraiment

**Files:** Modify `P/NadClient.kt` ; Test `PT/NadClientTest.kt`

**Interfaces — Produces:** constructeur et fonctions publiques de `NadClient` inchangés. Garanties nouvelles : envoi dans l'ordre ; après le retour de `stop()`, plus aucun appel de `onState`, `onConnected` ou `onEvent`.

- [ ] **Step 1: Écrire les tests** contre un faux ampli local :
  - `commandsArriveInOrder` : 1 000 paires `set("Volume","$i.1")` puis `set("Volume","$i.2")` ; dans la liste reçue, `$i.2` n'est jamais suivi de `$i.1`, et la dernière reçue est `999.2`.
  - `waitingVolumesCollapse` : 200 volumes et un `set("Mute","On")` sans pause ; le dernier volume reçu est le dernier demandé et `Main.Mute=On` arrive exactement une fois.
  - `nothingAfterStop` : 200 clients arrêtés de 0 à 1 ms après `start()` ; 0 rappel après le retour de `stop()`.
  - `stopClosesPendingConnection` : après `stop()`, le faux ampli voit toute connexion acceptée se fermer en moins d'une seconde.
  - `commandsWithoutConnectionAreDropped` : `set("Volume","-10.0")` avant la connexion, et entre une coupure et la reconnexion ; le faux ampli ne reçoit jamais `Main.Volume=-10.0`.
- [ ] **Step 2: Vérifier l'échec** : `./gradlew :protocol:test --tests '*NadClientTest*'` ; au moins `commandsArriveInOrder` et `nothingAfterStop` échouent.
- [ ] **Step 3: Implémenter.** Une file et un fil d'écriture par connexion, jetés avec elle. Ajouter une ligne `Main.Volume=` retire celle qui attend. Le socket est mémorisé avant `connect()` pour que `stop()` le ferme. Les rappels et `stop()` partagent un verrou réentrant, avec test de `running` à l'intérieur. Le ping reste toutes les `pingMs`, quel que soit le trafic.
- [ ] **Step 4: Vérifier** : `./gradlew :protocol:test` passe trois fois de suite avec `--rerun-tasks`.
- [ ] **Step 5: Commit** `Ordered command queue, clean client stop`

### Task 3: Recherche limitée au Wi-Fi et à l'Ethernet

**Files:** Create `P/Search.kt`, `PT/SearchTest.kt` ; Modify `P/Discovery.kt`, `A/MainActivity.kt`, `AndroidManifest.xml`

**Interfaces — Produces:**

```kotlin
fun subnetHosts(own: List<java.net.InetAddress>): List<String>   // remplace localSubnetHosts()
fun shouldSearch(visible: Boolean, hasState: Boolean, scanning: Boolean): Boolean
sealed interface ScanOutcome {
    data object Ignore : ScanOutcome
    data object NoAmp : ScanOutcome
    data class Connect(val host: String) : ScanOutcome
    data class Choose(val hits: Map<String, String>) : ScanOutcome
}
fun scanOutcome(hits: Map<String, String>, visible: Boolean, hasState: Boolean): ScanOutcome
```

- [ ] **Step 1: Écrire les tests** : `subnetHosts` de `192.168.1.30` donne 253 adresses sans `.30` ; deux adresses du même /24 ne donnent pas de doublon ; IPv6 et adresse publique ne donnent rien ; `shouldSearch` n'est vrai que pour `(true, false, false)` ; `scanOutcome` rend `Ignore` si invisible ou si un état existe, puis `NoAmp`, `Connect` ou `Choose` pour 0, 1 ou 2 résultats.
- [ ] **Step 2: Vérifier l'échec** : `./gradlew :protocol:test --tests '*SearchTest*'`.
- [ ] **Step 3: Implémenter dans `protocol`** et vérifier que les tests passent.
- [ ] **Step 4: Brancher `MainActivity`.** Ajouter la permission `ACCESS_NETWORK_STATE`. Lire les adresses par `ConnectivityManager` : réseaux `TRANSPORT_WIFI` ou `TRANSPORT_ETHERNET`, sans `TRANSPORT_VPN`. `onStop` rend l'écran invisible ; `onStart` relance `find()` si `shouldSearch`. Chaque client créé reçoit un numéro : tout message d'un ancien numéro est ignoré dans `runOnUiThread`. `onDestroy` retire tous les messages du `Handler`.
- [ ] **Step 5: Vérifier** : `./gradlew :protocol:test :app:assembleDebug`.
- [ ] **Step 6: Commit** `Search only on Wi-Fi/Ethernet, resume it when the app comes back`

### Task 4: Volume, journal, mises à jour et langue côté app

**Files:** Create `A/Language.kt` ; Modify `P/Update.kt`, `PT/NadClientTest.kt` (`UpdateTest`), `A/MainActivity.kt`, `A/Ui.kt`, `A/Fancy.kt`, `A/VolumeKeyService.kt`, `A/ConnLog.kt`, `app/build.gradle.kts`, `PROTOCOL.md`

**Interfaces**
- Consumes : `VolumeControl`, `KnobTurn`, `formatDb` (tâche 1).
- Produces : `fun updateCheckDue(now: Long, last: Long): Boolean` ; `fun Context.withAppLanguage(): Context` ; dans `Amp`, `shownVolume: Float?` et `atLimit: Boolean` ; dans `Actions`, `stepVolume: (Float) -> Unit` et `moveVolume: (Float) -> Unit`.

- [ ] **Step 1: Test** `updateCheckDue` : faux à 23 h 59, vrai à 24 h, vrai si `last` est dans le futur, vrai si `last == 0`. Vérifier l'échec, implémenter, vérifier.
- [ ] **Step 2: Activité et écran.** Un seul `VolumeControl` dans l'activité, alimenté par `Power` et `Volume`. Après chaque commande ou écho, mettre à jour `shownVolume` et `atLimit`, et refaire cette mise à jour `CONFIRM_MS` plus tard. Boutons, molette et touches passent par `stepVolume` ou `moveVolume` ; supprimer `pending`, `drag` et `coerceAtMost` de `VolumeCard`. La molette utilise `KnobTurn` et garde l'envoi limité à un par 80 ms, plus un au relâchement.
- [ ] **Step 3: Touches du téléphone.** Ampli non connecté ou en veille : l'appui règle le téléphone. Volume inconnu ou montée refusée : l'appui est consommé, rien n'est envoyé.
- [ ] **Step 4: Service.** Même `VolumeControl`, limite relue dans les préférences à chaque appui, `Power` suivi. Après un refus, `provider.currentVolume` revient à la valeur affichée. Textes de notification lus par `withAppLanguage()` ; changer la langue relance le service s'il tourne.
- [ ] **Step 5: Journal.** Retirer les lignes d'appui de volume. Écriture par un exécuteur à un fil, liste Compose modifiée sur le fil principal seulement, ordre conservé, 300 lignes au plus.
- [ ] **Step 6: Mises à jour.** `updateAt` est enregistré avant la requête automatique, donc aussi en cas d'échec.
- [ ] **Step 7: Version** 0.1.2 (`versionCode` 3) ; retirer la note en double de `PROTOCOL.md`.
- [ ] **Step 8: Vérifier** : `./gradlew :protocol:test :app:lintDebug :app:assembleDebug`, sans nouvelle erreur de lint ; `grep -n 'coerceAtMost\|volume key' -r app/src/main/kotlin` ne renvoie rien.
- [ ] **Step 9: Commit** `Use the volume rule everywhere, quieter log, daily update check (0.1.2)`

**Point d'arrêt :** livrer l'APK debug au mainteneur, qui teste sur son C 338 : molette rapide, + et − répétés, limite sous le volume en cours, coupure Wi-Fi, veille, touches en arrière-plan.

---

# Partie 2 : socle

### Task 5: Dépendances à jour

**Files:** Modify `build.gradle.kts`, `app/build.gradle.kts`, `protocol/build.gradle.kts`, `settings.gradle.kts`, `gradle/wrapper/*`, `README.md`

Versions stables relevées le 2026-12-23 : Gradle 9.9.4 (le plugin Android 9.5 exige au moins 9.6.0), plugin Android 9.5.3, Kotlin 2.5.0, Compose BOM 2026.12.00 (exige `compileSdk` 37.1), activity-compose 1.13.1.

- [ ] **Step 1: Wrapper** : `./gradlew wrapper --gradle-version 9.9.4`, deux fois.
- [ ] **Step 2: Plugins.** Retirer `org.jetbrains.kotlin.android` et `kotlinOptions`, devenus inutiles avec le Kotlin intégré. Garder les plugins `jvm` et `compose` en 2.5.0. `compileSdk` passe à 37.1 ; installer cette plateforme.
- [ ] **Step 3: JDK 17 automatique** : plugin `org.gradle.toolchains.foojay-resolver-convention` 1.0.0 dans `settings.gradle.kts`.
- [ ] **Step 4: Vérifier** : `./gradlew clean :protocol:test :app:lintDebug :app:assembleDebug :app:assembleRelease --warning-mode all`. En cas d'incompatibilité, prendre la version stable précédente du seul composant fautif et l'expliquer dans le commit.
- [ ] **Step 5: README** : plateforme SDK exigée.
- [ ] **Step 6: Commit** `Update Gradle, Android plugin, Kotlin and Compose`

### Task 6: Tests d'écran et CI

**Files:** Create `.github/workflows/ci.yml`, `AT/SmokeTest.kt` ; Modify `app/build.gradle.kts`

**Interfaces — Produces:** `./gradlew :app:testDebugUnitTest` exécute des tests Compose ; `./gradlew :app:recordRoborazziDebug` écrit des PNG dans `app/build/outputs/roborazzi/`.

- [ ] **Step 1: Dépendances de test** : Robolectric 4.18.1, Roborazzi et roborazzi-compose 1.82.0, `ui-test-junit4` et `ui-test-manifest` (debug) par la BOM. `isIncludeAndroidResources = true`, SDK Robolectric 35.
- [ ] **Step 2: `SmokeTest`** : afficher `Screen` avec `Power=On` et `Volume=-27.0`, vérifier que `-27.0` est visible.
- [ ] **Step 3: Vérifier** : `./gradlew :app:testDebugUnitTest` passe, et échoue si on attend `-28.0`.
- [ ] **Step 4: CI** à chaque `push` et `pull_request`, `permissions: contents: read`, JDK 17, cache Gradle : `:protocol:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`. APK debug en artefact. Actions épinglées par SHA.
- [ ] **Step 5: Commit** `Compose tests and CI`, puis vérifier que l'exécution est verte sur GitHub (demande l'accès en écriture au dépôt).

---

# Partie 3 : façade (0.2.0)

### Task 7: Segments et finitions

**Files:** Create `P/Segments.kt`, `PT/SegmentsTest.kt`, `A/Finish.kt`, `AT/FinishTest.kt`

**Interfaces — Produces:**

```kotlin
enum class Seg { A, B, C, D, E, F, G }                      // ordre standard, A en haut, G au milieu
data class Cell(val on: Set<Seg>, val dot: Boolean)
fun displayCells(db: Float?, muted: Boolean): List<Cell>    // toujours 4 cellules : signe ou vide, puis 3 chiffres

enum class FinishChoice { Auto, Graphite, Black, Light }
fun migrateFinish(stored: String?): FinishChoice
data class Finish(val panelTop: Color, val panelBottom: Color, val silk: Color, val knobTop: Color, val knobBottom: Color,
    val edge: Color, val rim: Color, val buttonLight: Color, val buttonMid: Color, val buttonDark: Color, val well: Color, val dark: Boolean)
fun finishOf(choice: FinishChoice, systemDark: Boolean): Finish
val LocalFinish: ProvidableCompositionLocal<Finish>
@Composable fun FacadeTheme(choice: FinishChoice, content: @Composable () -> Unit)
object Vfd { val lit: Color; val unlit: Color; val ghost: Color; val glass: Color }
object Led { val blue: Color; val amber: Color }
```

| Couleur | Graphite | Noir pur | Claire |
|---|---|---|---|
| panelTop / panelBottom | 2E2F33 / 232428 | 000000 / 000000 | D3D4D7 / BFC0C4 |
| silk | DCDDE0 | DCDDE0 | 26272A |
| knobTop / knobBottom | 47484E / 393A3F | 26272A / 1A1B1E | E6E7E9 / CCCDD1 |
| edge / rim | 0C0D0F / 55565C | 08080A / 3A3B40 | 77787D / F7F7F8 |
| buttonLight / Mid / Dark | 55565C / 17181A / 08080A | 45464B / 121315 / 050506 | FBFBFC / BCBDC2 / 94959B |
| well | 121315 | 0D0E10 | 8B8C92 |

`Vfd` : lit CFE6FF, unlit 6F7C8C, ghost 12161B, glass 020203. `Led` : blue 5B8CFF, amber FFA526.

- [ ] **Step 1: Tests `SegmentsTest`** : `-27.0` donne signe `{G}`, `2` = `{A,B,D,E,G}`, `7.` = `{A,B,C}` avec point, `0` = tout sauf G ; `5f` et `-5f` ont une cellule de dizaines vide ; `12f` n'a pas de signe ; muet et `null` donnent `---` (première cellule vide, `{G}` sur les trois autres).
- [ ] **Step 2: Tests `FinishTest`** : `null` → Graphite ; System → Auto ; Light → Light ; Amoled → Black ; Dark, Nad, Dracula et inconnu → Graphite ; un nom de `FinishChoice` reste lui-même ; contraste `unlit` sur `glass` et `silk` sur les deux teintes de façade ≥ 4,5 pour chaque finition.
- [ ] **Step 3: Vérifier l'échec, implémenter, vérifier.** La finition est enregistrée dans une nouvelle clé `finish` ; l'ancienne clé `theme` n'est lue que si `finish` est absente. `Light` existe dans les deux énumérations, sans ambiguïté. `FacadeTheme` dérive aussi un `ColorScheme` Material pour les menus, avec `Led.blue` comme couleur principale (assombrie en finition claire pour tenir 4,5:1).
- [ ] **Step 4: Commit** `Seven-segment digits and panel finishes`

### Task 8: Composants de façade

**Files:** Create `A/Panel.kt`, `A/Display.kt`, `A/Knob.kt`, `AT/PanelTest.kt` ; Modify `strings.xml` (deux langues)

**Interfaces**
- Consumes : tâche 7, `KnobTurn`.
- Produces :

```kotlin
@Composable fun Faceplate(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit)
@Composable fun Silk(text: AnnotatedString, modifier: Modifier = Modifier)          // échelle de police plafonnée à 1,3
enum class LedState { Off, Blue, BlueBlink, Amber, White }
@Composable fun PanelButton(label: String?, description: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean = true, state: String? = null, selected: Boolean? = null, led: LedState = LedState.Off, size: Dp = 48.dp)
@Composable fun DisplayWindow(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit)
@Composable fun VolumeDigits(cells: List<Cell>, lit: Boolean, modifier: Modifier = Modifier)
@Composable fun Legend(text: String, lit: Boolean, modifier: Modifier = Modifier)
@Composable fun VolumeKnob(value: Float?, limit: Float, enabled: Boolean, description: String, onMove: (Float) -> Unit, modifier: Modifier = Modifier)
```

- [ ] **Step 1: Tests `PanelTest`** : un `PanelButton` mesure au moins 48 dp, annonce sa description et son état, et n'appelle pas `onClick` s'il est inactif ; `VolumeKnob` expose −27 dans `ProgressBarRangeInfo`, `setProgress(-30f)` appelle `onMove(-30f)`, et ne fait rien s'il est inactif ; faire glisser d'un quart de tour vers la droite appelle `onMove` avec une valeur supérieure.
- [ ] **Step 2: Vérifier l'échec, implémenter d'après la maquette, vérifier.** Reflets et ombres en dégradés Compose, sans image. Chiffres inclinés de 8°. Vibration par dB sur la molette et à l'appui des boutons. Voyant fixe si `ANIMATOR_DURATION_SCALE` vaut 0.
- [ ] **Step 3: Capturer** les composants dans les trois finitions et comparer à la maquette.
- [ ] **Step 4: Commit** `Front-panel components`

### Task 9: Écran principal, dispositions A et B

**Files:** Create `A/Remote.kt`, `AT/RemoteTest.kt` ; Modify `A/MainActivity.kt`, `strings.xml` (deux langues)

**Interfaces**
- Consumes : tâche 8 ; `Amp.shownVolume`, `Amp.atLimit`, `Actions.stepVolume`, `Actions.moveVolume` (tâche 4).
- Produces :

```kotlin
enum class AmpStatus { On, Standby, Lost, None }
fun ampStatus(s: Map<String, String>, connected: Boolean): AmpStatus   // None tant que Power est inconnu
enum class SourceLayout { Display, Buttons }                           // préférence "sources", Display par défaut
fun modelLabel(model: String?): String                                 // "NADC338" -> "C 338" ; autre : tel quel ; null : "C 338"
@Composable fun RemoteScreen(amp: Amp, a: Actions, onMenu: () -> Unit)
```

`Amp` gagne `finish: FinishChoice` et `sources: SourceLayout` ; `Actions` gagne `setFinish` et `setSources`.

- [ ] **Step 1: Tests `RemoteTest`**
  - `ampStatus` : une assertion par valeur ; `modelLabel` : les trois cas.
  - A : toucher PHONO envoie `Source=Phono` ; BLUETOOTH est annoncé sélectionné pour `Wireless` ; − et + appellent `stepVolume(∓1f)`.
  - B : huit boutons de source, ni − ni +, seul l'actif est sélectionné.
  - Veille : alimentation envoie `Power=On`, MENU s'ouvre, les autres commandes sont inactives, afficheur éteint.
  - Connexion perdue : « Reconnexion… » visible, seul MENU est actif.
  - Limite : volume −10 et limite −20 affichent −10,0 et LIMIT allumé.
  - Muet : `---` et MUTE allumé ; toucher MUTE envoie `Mute=Off`.
  - Source inconnue `HDMI` : affichée telle quelle, aucune source sélectionnée, pas de crash.
  - Taille : à 360 × 740 dp, A et B montrent toutes leurs commandes sans défilement ; à 320 × 560 dp et police 1,5×, tout reste atteignable en défilant ; à 800 × 360 dp, afficheur à gauche et volume à droite.
- [ ] **Step 2: Vérifier l'échec**, puis implémenter. Paysage dès que la largeur dépasse la hauteur et 600 dp ; portrait limité à 480 dp de large ; molette entre 180 et 250 dp. L'afficheur annonce les changements d'état à TalkBack sans répéter chaque dB.
- [ ] **Step 3: Vérifier** : `./gradlew :app:testDebugUnitTest`.
- [ ] **Step 4: Brancher** `RemoteScreen` dans `MainActivity` pour On, Standby et Lost ; l'ancien panneau de réglages s'ouvre encore par MENU.
- [ ] **Step 5: Commit** `Front-panel remote screen with two source layouts`

### Task 10: Écran sans ampli

**Files:** Create `A/Connect.kt`, `AT/ConnectTest.kt` ; Modify `A/MainActivity.kt`, `strings.xml` (deux langues)

**Interfaces — Produces:** `@Composable fun ConnectScreen(amp: Amp, a: Actions, onMenu: () -> Unit)`

- [ ] **Step 1: Tests** : pendant la recherche, message visible et bouton de recherche inactif ; deux amplis trouvés sont listés et toucher le second appelle `connect` avec son adresse ; `host:abc` affiche l'erreur d'adresse ; `192.168.1.30` appelle `connect("192.168.1.30", 30001)` ; MENU toujours actif.
- [ ] **Step 2: Vérifier l'échec, implémenter, vérifier.** Même façade, message dans l'afficheur, voyant selon le tableau des états de la spec.
- [ ] **Step 3: Commit** `Front-panel connect screen`

### Task 11: MENU et retrait de l'ancienne interface

**Files:** Create `A/Menu.kt`, `AT/MenuTest.kt` ; Modify `A/MainActivity.kt`, `A/Finish.kt`, `res/values*/themes.xml`, `strings.xml` (deux langues) ; Create `res/values-v31/themes.xml` ; Delete `A/Ui.kt`, `A/Fancy.kt`, `A/Themes.kt`

**Interfaces — Produces:** `@Composable fun MenuScreen(amp: Amp, a: Actions, onClose: () -> Unit)`

- [ ] **Step 1: Tests** : quatre sections présentes (Ampli, Application, Avancé, À propos) ; choisir « Un bouton par source » appelle `setSources(Buttons)` ; choisir une finition appelle `setFinish` ; les réglages de l'ampli sont inactifs en veille ; « Choisir un autre ampli » ferme le menu et appelle `forget` ; une mise à jour disponible apparaît en haut et allume le voyant MENU ; le retour système ferme le menu.
- [ ] **Step 2: Vérifier l'échec**, puis implémenter le contenu listé dans la spec, section MENU. Ouverture mémorisée par `rememberSaveable`, pour survivre au changement de langue.
- [ ] **Step 3: Lancement** : fond de fenêtre et écran de démarrage (API 31+) en 232428, puis couleur de la finition dès `onCreate`.
- [ ] **Step 4: Supprimer** les trois anciens fichiers et les chaînes inutilisées ; `SmokeTest` utilise `RemoteScreen`.
- [ ] **Step 5: Vérifier** : `./gradlew :protocol:test :app:testDebugUnitTest :app:lintDebug :app:assembleRelease` ; aucune chaîne inutilisée ni traduction manquante au lint ; `grep -rniE 'EE2E25|FF5449|C9241C' app/src` ne renvoie que l'icône.
- [ ] **Step 6: Commit** `Full-screen menu, remove the old interface`

### Task 12: Icône, captures, README et version

**Files:** Modify `ic_launcher_foreground.xml`, `ic_launcher_monochrome.xml`, `ic_stat_power.xml`, `ic_launcher_background.xml`, `docs/icon.svg`, `docs/icon-512.png`, `docs/logo.png`, `docs/banner.png`, `docs/screenshots/*`, `README.md`, `app/build.gradle.kts` ; Create `AT/ScreenshotTest.kt`

- [ ] **Step 1: Icône** : fond 232428, bouton de volume lisse vu de face (47484E, bord 0C0D0F), voyant 5B8CFF au-dessus ; version monochrome en contour. Tout tient dans la zone sûre de 66 dp.
- [ ] **Step 2: `ScreenshotTest`** : A et B × trois finitions, chaque ligne du tableau des états, MENU, français et anglais, 360 × 740, paysage, police 1,5×. Regarder chaque image et corriger tout chevauchement, texte coupé ou écart avec la maquette.
- [ ] **Step 3: Documentation** : remplacer les captures, la bannière et le logo ; dans le README, décrire les finitions, les deux dispositions et la limite de volume.
- [ ] **Step 4: Version** 0.2.0 (`versionCode` 4).
- [ ] **Step 5: Vérifier** : `./gradlew clean :protocol:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease`, puis CI verte.
- [ ] **Step 6: Commit** `New icon, screenshots and README (0.2.0)`

**Point d'arrêt final :** le mainteneur teste l'APK sur son téléphone et son C 338 (volume, sources, veille, reconnexion, touches en arrière-plan, TalkBack), puis signe et publie.
