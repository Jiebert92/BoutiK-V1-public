# CP-FUNC09

Lire PROJECT_MASTER_CP-FUNC09.md en premier.

Sources cumulatives non compilées sur Android. Tests et preuves dans evidence/CP-FUNC09/.

Rejouer :
```sh
python -m unittest discover -s risk-prototype -p "test*.py" -v
python -m unittest discover -s tools -p "test*.py" -v
python validate_sources.py
python tools/check_release.py
```
Le dernier contrôle reste bloqué sans Gradle et preuves natives.
