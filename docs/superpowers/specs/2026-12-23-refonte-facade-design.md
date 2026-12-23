# NAD Open Remote : correctifs, socle technique et refonte « façade »

Date : 2026-12-23. Statut : à valider.
Les points marqués **(choix proposé)** sont des décisions de rédaction, pas des demandes explicites.

## Intention

L'app doit se lire comme une extension du NAD C 338 : mêmes matières, mêmes commandes, même vocabulaire que la façade de l'ampli. Le style actuel (cartes, pastilles, accent rouge) ne convient pas : il n'y a pas de rouge sur la façade. L'audit a aussi relevé des bugs, à corriger avant la refonte.

## Objectifs

- Une télécommande dont l'écran principal reprend les codes de la façade et tient sur un écran de téléphone courant.
- Un volume fiable : la dernière valeur demandée est celle que l'ampli reçoit en dernier, et l'affichage finit toujours sur le volume réel de l'ampli.
- Une vérification automatique du build et des tests à chaque push.

## Hors périmètre

Widget, tuile de réglages rapides, prise en charge d'autres amplis, commandes de lecture, signature et publication des releases (faites par le mainteneur, qui détient la clé).

## À éviter

- Reprendre le logo NAD ou laisser croire à une app officielle.
- Un décor réaliste qui gêne l'usage : cibles trop petites, textes illisibles, commandes incompréhensibles pour TalkBack.
- Envoyer à l'ampli un volume supérieur à la limite choisie.

## Contraintes

Android 8.0 (API 26) minimum, Jetpack Compose, module `protocol` en Kotlin pur sans dépendance Android, anglais et français, ni traceur ni compte. Pas de nouvelle dépendance d'exécution. L'app reste sous GPL-3.0-or-later.

## Approches étudiées

Pour les sources (l'ampli n'a que deux boutons `<` et `>`) :

- **A. Sources dans l'afficheur.** Façade épurée, grand bouton de volume, place pour − et +. Il est moins évident que les noms se touchent.
- **B. Un bouton par source.** Immédiatement compréhensible, mais plus chargé, et sans − ni +.

**Décision : A par défaut, B au choix dans les réglages.** Les deux partagent les mêmes composants ; seule la disposition change.

Pour les thèmes : garder six thèmes, ou passer à des finitions de façade. **Décision : trois finitions et un mode automatique.** Dracula et Material You disparaissent.

Pour la livraison. **Décision : trois étapes**, dans l'ordre ci-dessous.

## Étape 1 : correctifs (0.1.2)

1. **Ordre des commandes.** Un seul fil d'écriture par connexion envoie les commandes dans l'ordre. Si plusieurs volumes attendent, seul le dernier est envoyé. Les commandes demandées sans connexion sont abandonnées, jamais rejouées à la reconnexion.
2. **Arrêt d'un client.** `stop()` ferme aussi une connexion en cours d'établissement. Après `stop()`, un client ne transmet plus ni état, ni connexion, ni événement. Côté app, les messages déjà en file d'un ancien client sont ignorés.
3. **Volume affiché et limite.** La valeur affichée est celle de l'ampli, même au-dessus de la limite. Pendant un geste, et jusqu'à la confirmation ou 1,2 s au plus, l'app montre la valeur demandée pour que l'affichage suive le doigt **(choix proposé)**. Règle unique pour le bouton rotatif, − et +, les touches du téléphone et le service en arrière-plan : on ne monte jamais au-dessus de la limite ; si l'ampli est déjà au-dessus, monter ne fait rien et descendre part de la valeur réelle, sans saut. Plancher à −80 dB. Tant que le volume est inconnu, ces commandes ne font rien. La règle vit dans `protocol` et y est testée. En veille, aucune commande de volume n'est envoyée : app ouverte, les touches règlent le son du téléphone ; en arrière-plan, l'appui est ignoré **(choix proposé)**. La commande brute (Avancé) n'est pas bridée.
4. **Appuis rapides.** Chaque appui part de la dernière valeur demandée si elle date de moins de 1,2 s et n'est pas confirmée, sinon de la valeur de l'ampli.
5. **Recherche automatique.** Elle s'arrête en quittant l'écran et reprend au retour si aucun état d'ampli n'a encore été reçu. Après la perte d'un ampli déjà connecté, l'app ne réessaie que son adresse, pour ne jamais basculer seule sur un autre ampli de la maison ; MENU permet d'en choisir un autre **(choix proposé)**. Un résultat de recherche est ignoré si une connexion a abouti entre-temps ou si l'écran est détruit.
6. **Réseaux sondés.** Seulement le Wi-Fi et l'Ethernet, jamais le réseau mobile ni un VPN. Cela demande la permission `ACCESS_NETWORK_STATE`, accordée sans question à l'utilisateur.
7. **Mises à jour.** Une vérification automatique toutes les 24 h au plus, tentatives échouées comprises.
8. **Journal.** Les appuis de volume n'y sont plus écrits. L'écriture du fichier quitte le fil principal, et la liste affichée n'est modifiée que sur celui-ci.
9. **Service en arrière-plan.** Sa notification suit la langue choisie dans l'app.
10. **Documentation.** Retirer la note en double de `PROTOCOL.md`.

Tests : les points 1 à 4 ont des tests automatiques dans `protocol`, écrits avant le correctif. Ceux des points 1 et 2 reprennent les reproductions de l'audit.

## Étape 2 : socle

- GitHub Actions à chaque push et pull request : tests de `protocol`, lint Android, APK debug. Aucun secret de signature dans la CI.
- Gradle, plugin Android, Kotlin, Compose et activity-compose passent aux dernières versions stables compatibles entre elles. `compileSdk` suit ce qu'elles exigent ; `minSdk` et `targetSdk` ne bougent pas **(choix proposé)**, car un changement de `targetSdk` modifie le comportement du service et mérite son propre test sur téléphone.
- Aucun changement visible. Pas de release dédiée.

## Étape 3 : façade (0.2.0)

Référence visuelle : `2026-12-23-facade-mockup.png`. Elle fixe la direction et les proportions, pas les pixels.

### Vocabulaire commun

- **Façade** mate, grain très léger, sans carte.
- **Inscriptions** blanches (sombres en finition claire), petites, au-dessus des commandes, en anglais comme sur l'ampli : MENU, BASS EQ, MUTE, VOLUME, STREAMING, BLUETOOTH, TV, PHONO, COAX 1, COAX 2, OPT 1, OPT 2. Les descriptions pour TalkBack sont traduites.
- **Afficheur** noir encastré, coins arrondis, liseré fin, chiffres à sept segments inclinés blanc bleuté, dessinés dans l'app. Les mentions éteintes restent lisibles (contraste d'au moins 4,5:1), sauf en veille.
- **Boutons** ronds bombés dans un logement noir. Ils s'enfoncent légèrement, avec une vibration.
- **Bouton de volume** lisse, sans repère ni arc. On le tourne en relatif, comme aujourd'hui, avec une vibration par dB et la même finesse à fort volume.
- **Aucun rouge.** L'en-tête porte « Open Remote for **C 338** » ; pour un autre modèle, le nom renvoyé par l'ampli.

### Disposition A (défaut)

De haut en bas : alimentation, nom, MENU ; afficheur avec BASS EQ, MUTE, LIMIT, volume et les huit sources sur deux rangées ; boutons BASS EQ et MUTE ; bouton VOLUME ; − à gauche et + à droite. Toucher un nom de source la sélectionne ; il réagit au toucher.

### Disposition B

L'afficheur ne montre que la source active, les états et le volume. Huit boutons de source, avec un voyant sur l'active. Le bouton VOLUME, avec BASS EQ à gauche et MUTE à droite. Pas de − ni de +.

### États

| État | Voyant d'alimentation | Afficheur | Commandes actives |
|---|---|---|---|
| Allumé | bleu fixe | source, états, volume | toutes |
| Muet | bleu fixe | `---` et MUTE allumé, comme l'ampli | toutes |
| Limite atteinte ou dépassée | bleu fixe | LIMIT allumé, volume réel | toutes, monter ne fait rien |
| Veille | orange fixe | éteint | alimentation, MENU |
| Connexion perdue | bleu clignotant | dernier état atténué et « Reconnexion… » | MENU |
| Aucun ampli | bleu clignotant pendant la recherche, sinon éteint | message de recherche | recherche, choix d'un ampli, adresse manuelle, MENU |

- Les coupures de moins de 2,5 s restent invisibles, comme aujourd'hui.
- Si les animations système sont désactivées, le voyant ne clignote pas : le texte porte l'information. Aucun état n'est indiqué par la seule couleur.
- L'écran sans ampli reprend la façade et l'afficheur ; ses champs et listes suivent la finition.

### MENU

Un écran plein **(choix proposé)**, avec retour, remplace le panneau actuel. Il suit la finition et ses textes sont traduits :

- **Ampli** : auto-sense, veille automatique, luminosité de l'afficheur de l'ampli, modèle, firmware, valeurs en lecture seule, adresse, choisir un autre ampli. Les réglages de l'ampli sont inactifs en veille ou sans connexion.
- **Application** : finition, disposition des sources, langue, limite de volume, touches du téléphone, arrière-plan, mises à jour.
- **Avancé** : commande brute, journal de connexion.
- **À propos** : version, licence, liens, mention « non officielle ».

Le réglage de disposition s'appelle « Sources » : « Dans l'afficheur » ou « Un bouton par source ». Il s'applique tout de suite et reste mémorisé.

Une mise à jour disponible allume un voyant sur le bouton MENU et s'affiche en haut du menu ; elle ne prend plus de place sur l'écran principal **(choix proposé)**.

### Finitions

Graphite, noir pur (fond #000000), claire, et automatique (claire ou graphite selon le téléphone).

- Nouvelle installation : graphite, la finition de l'ampli **(choix proposé)**.
- Mise à jour depuis une ancienne version : Appareil → automatique ; Clair → claire ; AMOLED → noir pur ; Sombre, NAD et Dracula → graphite.
- L'écran de lancement ne doit pas flasher en blanc avec une finition sombre.

### Tailles d'écran et accessibilité

- Tout tient sans défiler à partir de 360 × 740 dp utiles, taille de police par défaut. En dessous, le bouton de volume rétrécit jusqu'à 180 dp, puis l'écran défile.
- En paysage : afficheur et boutons à gauche, volume à droite. Sur tablette, la façade est centrée, 480 dp de large au plus en portrait.
- Cibles d'au moins 48 dp. Les textes suivent la taille de police du téléphone ; les inscriptions de façade plafonnent à 1,3× pour ne pas se chevaucher.
- TalkBack : alimentation, sources, états et volume (réglable) sont annoncés avec leur valeur. En disposition B, le bouton de volume reste réglable au lecteur d'écran.

### Documentation

README : nouvelles captures, bannière, liste des fonctions (finitions, dispositions). L'icône rouge est redessinée dans les codes de la façade **(choix proposé)**.

## Critères de réussite

- Les tests de l'étape 1 échouent avant les correctifs et passent après.
- La CI est verte à chaque étape.
- Captures vérifiées pour A et B, les trois finitions, chaque état du tableau, le français et l'anglais, un petit écran, le paysage et une police agrandie.
- Le mainteneur confirme sur son C 338 et son téléphone le volume, les sources, la veille, la reconnexion et les touches en arrière-plan. Aucun ampli n'est accessible depuis l'environnement de développement.

## Laissé au constructeur

Découpage des fichiers, rendu exact des matières, dimensions fines, outil de capture, dessin de l'icône.
