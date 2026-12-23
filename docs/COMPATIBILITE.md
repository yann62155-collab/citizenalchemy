# Rapport de compatibilité

| Élément | Situation |
|---|---|
| NeoForge 21.1.215, Minecraft 1.21.1, Java 21 | Versions fixées dans `gradle.properties`. Aucun mixin. |
| Potions vanilla | Non modifiées. L'alambic vanilla garde sa règle Citizen Métiers. |
| Citizen Métiers | Lecture de `Jobs.of(UUID)`, métier `potionniste`. Aucun changement dans le mod. |
| Citizen Economy | Dit qui est employé d'une entreprise `POT`. Les ventes de potions passent par lui. Aucun changement dans le mod. |
| Citizen Médical | Les remèdes agissent sur les effets du jeu, pas sur les blessures de Citizen Médical. L'Essence de Phoenix annule la mort avant les autres mods. |
| Citizen Minimap, Hub, Craft | Aucun lien direct. |
| Joueurs Xbox / Bedrock | L'interface, les blocs et les objets demandent le mod côté client. Non vérifié à travers Geyser. |

## Vérifié à chaque compilation

- Règles, tests exécutés et réussis : catalogue complet, aucune recette bloquée, qualité, expérience limitée, recherche, infusions, fichiers invalides.
- Compilation avec NeoForge 21.1.215 et tests sur serveur (`runGameTestServer`) : chaque recette est fabriquée puis récupérée, métier obligatoire, refus sans perte, sauvegardes, effets, étagère.

## À vérifier en jeu

- Partie à plusieurs avec de vrais joueurs, en même temps que tous les mods Citizen.
- Rendu des blocs, des plantes et de l'interface sur un vrai client.
- Lecture du métier `POT` avec Citizen Economy et Citizen Métiers installés ensemble.
- Équilibre des prix, des temps et des effets.
