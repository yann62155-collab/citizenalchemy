# CitizenAlchemy

Le métier de Potionniste pour le serveur Citizen. Minecraft 1.21.1, NeoForge 21.1.215, Java 21.

## Installation

1. Placer `citizenalchemy-1.0.0.jar` dans `mods/` du serveur **et** de chaque joueur.
2. Garder Citizen Economy et Citizen Métiers : ils disent qui est potionniste (entreprise à l'emblème `POT`) et fournissent les pièces d'écus.
3. Démarrer. Les réglages apparaissent dans `config/citizenalchemy/`.

Sans ces deux mods, le jeu démarre, mais seuls les admins peuvent pratiquer l'alchimie et les commandes payées sont refusées.

## Qui peut faire quoi

| | Patron et employés `POT` | Autres joueurs |
|---|---|---|
| Cueillir, planter, fabriquer, infuser, rechercher, étagères, parchemins | oui | non |
| Boire une potion, passer commande, ramasser le butin des créatures | oui | oui |

Les admins passent, sauf en mode test de Citizen Métiers.

## Débuter

1. Établi alchimique à l'établi vanilla : 2 fioles vides, 1 éclat d'améthyste, 4 planches, 1 établi (`fiole améthyste fiole / planche établi planche / planche vide planche`).
2. Grimoire : 1 livre, 1 fiole vide, 1 herbe médicinale.
3. Tout le reste (séchoir, chaudron, distillateur, serpes, table de recherche...) se fabrique depuis l'établi alchimique.

Une fabrication continue menu fermé, joueur éloigné ou déconnecté. Elle avance quand le serveur tourne et se récupère d'un clic droit sur l'appareil.

**Infusions** : plantes et seau d'eau dans le chaudron, 5 minutes. Le seau vide est rendu, trois infusions sortent, et un message prévient quand c'est prêt.

**Plantes** : 30 espèces poussent d'elles-mêmes dans l'Overworld, y compris sur une carte déjà générée, autour des potionnistes et à plus de 200 blocs du point d'apparition. Chacune a son biome, son bienfait médicinal et sa facilité de préparation, qui change la qualité obtenue.

## Commandes

`/alchimie` fait la même chose que `/alchemy`.

| Commande | Effet |
|---|---|
| `/alchemy` | Ouvre le grimoire (le tableau des commandes pour les autres métiers) |
| `/alchemy contrats` | Tableau des commandes, retrait des écus et des fioles |
| `/alchemy enseigner <joueur> <recette>` | Transmet une recette : rang 3, maîtrise 3, à moins de 6 blocs |

Niveau OP 2 :

| Commande | Effet |
|---|---|
| `/alchemy admin` | État du mod |
| `/alchemy admin joueur <joueur>` | Fiche et statistiques |
| `/alchemy admin contrat <recette> <quantité> <récompense> <jours>` | Commande du Royaume. La récompense est créée, pas prélevée. |
| `/alchemy admin annuler <n°>` | Annule une commande, chacun récupère son dû |
| `/alchemy admin evenement <minutes>` | Nuit alchimique : récoltes et butin doublés (0 pour arrêter) |
| `/alchemy admin semer <rayon>` | Sème des plantes du biome autour de soi |
| `/alchemy give <joueur> <recette> [qualité] [nombre]` | Donne une potion ou un objet |
| `/alchemy setlevel <joueur> <1-5>` | Change le rang |
| `/alchemy xp <joueur> <montant>` | Ajoute ou retire de l'expérience |
| `/alchemy recipe list` | Liste des recettes |
| `/alchemy recipe unlock <joueur> <recette ou tout>` | Débloque |
| `/alchemy recipe parchemin <joueur> <recette>` | Donne un parchemin précis |
| `/alchemy reload` | Relit les fichiers. Un fichier incorrect est refusé, rien ne change. |

## Réglages

- `recettes.json` : ajouter, modifier ou couper (`"active": false`) une recette, ses effets, sa durée, son rang.
- `ingredients.json` : fiches du grimoire, butin par créature, chance dans les coffres. N'importe quel objet du jeu peut devenir un ingrédient.
- `reglages.json` : rangs, qualité, expérience, repousse, biomes, contrats, pièces, fonctions à activer ou couper.

`icone` choisit la fiole affichée, de 1 à 43. `"tempsFixe": true` garde la même durée quel que soit le niveau de l'appareil.

Une zone de récolte, ou une ville où rien ne doit pousser (`interdite`) :

```json
"zones": [
  { "nom": "Capitale", "dimension": "minecraft:overworld", "x1": -300, "z1": -300, "x2": 300, "z2": 300, "plantes": [], "interdite": true },
  { "nom": "Vallée des herbes", "dimension": "minecraft:overworld", "x1": 1000, "z1": 0, "x2": 1400, "z2": 400, "plantes": [], "multiplicateur": 1.5 }
]
```

Pour réserver aussi l'artisanat de l'établi et du grimoire, ajouter `citizenalchemy:*` aux objets de la règle « Potions et totems » de Citizen Métiers.

## Relier un autre système d'argent

Le mod ne crée aucune monnaie : il utilise les pièces listées dans `pieces`. Pour le relier à CitizenBilling ou à un autre mod, implémenter `fr.citizen.alchemy.api.FournisseurEcus`, l'enregistrer au démarrage puis mettre son nom dans `fournisseurEcus` :

```java
Ecus.enregistrer("citizenbilling", new MonFournisseur());
```

## Sauvegardes

Progression, statistiques (total et par mois) et commandes : `world/data/citizenalchemy.dat`. Fabrications en cours et étagères : dans leur bloc.

## Compiler et tester

- `gradle build` : compilation et tests des règles.
- `gradle runGameTestServer` : tests sur un serveur NeoForge.

Police des titres : Almendra, licence SIL OFL 1.1.
