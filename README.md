# Widget Contrôles — Android

App Android gratuite (hors Play Store) qui affiche sur l'écran d'accueil l'état des
**Contrôles** du Portail Ambulance Santé & Service : procédures en retard et à
faire, signalements ouverts, et un bouton « Faire le contrôle ».

- **Tablette / PDA** : uniquement le véhicule rattaché à l'appareil, en grand.
- **Compte personnel** : tous les véhicules autorisés, les plus urgents d'abord.

Le code ne contient ni secret ni adresse : chaque appareil se connecte depuis le
Portail (Contrôles › Widget écran d'accueil) avec un code en lecture seule,
révocable à tout moment.

## Télécharger

Dernière version :
**https://github.com/DeveloppeurASS/widget-controles-ass/releases/latest/download/widget-controles-ass.apk**

## Installer

1. Ouvrir l'APK sur l'appareil et autoriser l'installation depuis cette source.
2. Portail › Contrôles › Widget écran d'accueil › « Connecter ce téléphone / cette
   tablette » › « Connecter le widget Android ».
3. Appui long sur l'écran d'accueil › Widgets › **Widget Contrôles ASS**.
   Sur une tablette, l'agrandir pour voir toutes les procédures.

## Compilation

GitHub Actions compile et publie l'APK à chaque modification sur `main`
(gratuit : dépôt public).

### Signature stable (recommandé)

Sans clé, chaque compilation est signée avec une clé de débogage différente : une
mise à jour oblige à désinstaller l'ancienne version. Pour l'éviter, créer une clé
une fois :

```bash
keytool -genkeypair -v -keystore widget.jks -alias widget -keyalg RSA -keysize 2048 -validity 10000
base64 -w0 widget.jks   # macOS : base64 -i widget.jks
```

Puis, dans Settings › Secrets and variables › Actions, ajouter
`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` (`widget`)
et `ANDROID_KEY_PASSWORD`. Ne jamais mettre `widget.jks` dans le dépôt.

Code : Kotlin, sans bibliothèque externe, Android 8 et plus.
