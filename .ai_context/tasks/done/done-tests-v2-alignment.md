# Alignement des tests sur le comportement actuel

Plan validé dans la conversation : conserver la sélection des specs à garder et adapter les tests.

- `DddActions.kt` et `TemplateProvider.kt` : renommage de `specsToDelete` en `specsToKeep`, sans changement de logique. Les specs sélectionnées restent conservées ; une sélection vide supprime les specs non permanentes.
- `TemplateProviderTest.kt` : comparaison des valeurs JSON avec Jackson plutôt que du formatage ; vérification de `startedAt` et du champ d'historique existant `date` comme dates ISO. Deux changements de tâche vérifient que l'historique JSON Lines conserve la première entrée.
- Le test contradictoire de sélection vérifie maintenant la conservation de la spec sélectionnée. Un test de nouvelle vision vérifie le nettoyage des anciennes specs et la conservation des fichiers permanents et de `.gitkeep`.
- `PanelIntegrationTest.kt` : initialisation des facteurs d'échelle système et utilisateur à `1f` avant les tests. Le lanceur JUnit direct n'exécute pas le démarrage IntelliJ qui précompute ces valeurs ; les assertions de disposition et de clic restent actives.

Validation : 36 tests ciblés réussis, puis 78 tests réussis avec Gradle (aucun échec, erreur ou test ignoré). La configuration JUnit IntelliJ « Whole project » termine également avec 78 tests réussis, code de sortie 0, sans « Must be precomputed ». Les tests SDD existants passent dans la suite complète.

Commandes : `bash gradlew test --tests ai.documentationfirst.ddd.TemplateProviderTest --tests ai.documentationfirst.ddd.PanelIntegrationTest --console=plain`, puis `bash gradlew test --console=plain`.

L'avertissement JVM sur le partage des classes reste non bloquant. Aucun changement de JDK, de `jdk.table.xml` ou de format des données persistées. L'inspection statique via l'outil IntelliJ a refusé les fichiers comme hors des racines de contenu ; la compilation et les exécutions de tests ont réussi.
