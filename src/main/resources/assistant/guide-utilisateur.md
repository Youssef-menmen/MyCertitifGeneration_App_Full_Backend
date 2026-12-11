# Guide utilisateur : Générateur de certificats EMSI

## Présentation
Application web de l'EMSI (membre de Honoris United Universities) pour générer des certificats PDF en masse à partir d'une liste d'étudiants (CSV) et d'un modèle de certificat.
- Les PDF sont générés directement dans le navigateur. Seuls l'historique des exports et les comptes admins sont enregistrés sur le serveur.
- L'envoi des certificats par email aux étudiants n'est pas disponible pour le moment.
- Le site a un mode sombre : bouton lune/soleil en haut à droite.
- Le serveur se met en veille après une période d'inactivité. La première action après une pause peut prendre 1 à 2 minutes, et le message « Serveur injoignable » peut alors apparaître : il suffit de patienter puis de réessayer.

## Connexion et compte
- On se connecte avec son nom d'utilisateur OU son email, plus le mot de passe. La session dure 8 heures, ensuite il faut se reconnecter.
- Après 5 échecs de connexion, l'identifiant est bloqué 15 minutes.
- Règle des mots de passe : au moins 8 caractères, avec au moins une lettre et un chiffre.
- Si le mot de passe est temporaire (première connexion, ou mot de passe réinitialisé par le super admin), l'application impose de le changer avant de continuer.
- **Mot de passe oublié** : lien « Mot de passe oublié ? » sur la page de connexion. On saisit son email et on reçoit un lien valable 2 heures, utilisable une seule fois. Le message affiché est volontairement le même que l'email existe ou non. Si rien n'arrive, il faut regarder dans les courriers indésirables ; les adresses @emsi.ma peuvent aussi être filtrées par le serveur mail de l'école.
- **Mon profil** : cliquer sur l'avatar (initiales) en haut à droite, puis « Mon profil ». On peut y modifier son nom complet, son email et son mot de passe (le mot de passe actuel est demandé). « Déconnexion » est dans le même menu.

## Générateur de certificats (page « Générateur »)
### 1. Liste des étudiants (CSV)
- Le fichier doit avoir les colonnes `nom;prenom;email`. Le séparateur « ; » ou « , » est détecté automatiquement, et les accents sont gérés (UTF-8).
- La colonne email est facultative. Sans elle, les fichiers sont nommés prenom_nom.
- Le bouton « Télécharger un exemple CSV » télécharge le fichier modèle `exemple_etudiants.csv` (à remplir, compatible Excel).
- Les lignes vides sont ignorées. En cas d'erreur de colonnes, l'application indique les en-têtes attendus.
- On peut aussi glisser-déposer le fichier dans la zone prévue.

### 2. Modèle de certificat
- On importe son propre modèle à chaque fois : un PDF (recommandé) ou une image PNG, JPG ou WEBP. Il n'y a pas de modèle par défaut.
- Pour un PDF de plusieurs pages, le nom est placé sur la page 1.
- Un PDF protégé ou illisible est refusé.

### 3. Style du nom
- Les réglages s'appliquent en direct dans l'aperçu ; il n'y a pas de bouton « Appliquer ».
- Polices disponibles : Playfair Display, Cinzel, Lora, Merriweather, Montserrat, Raleway, Open Sans, Roboto, Great Vibes, Pacifico. La police de l'aperçu est exactement celle du PDF exporté.
- Taille en points (de 6 à 200). Si le nom est trop long, il est réduit automatiquement pour ne pas dépasser 90 % de la largeur.
- Couleur : sélecteur ou pastilles rapides.
- Opacité de 0 % (transparent) à 100 % (opaque).
- Format du nom : « Prénom Nom », « Prénom NOM » ou « NOM Prénom ».
- « Réinitialiser le style » remet les valeurs par défaut.

### 4. Aperçu et placement du nom
- **Pour placer le nom, on clique sur l'aperçu, à l'endroit voulu** : le clic marque le centre du nom.
- La case « Repère » affiche ou masque la croix de placement. Le repère n'apparaît jamais dans le PDF.
- Les boutons « Précédent » et « Suivant » font défiler les étudiants.
- « Télécharger ce PDF » télécharge uniquement le certificat de l'étudiant affiché.

### 5. Export
- **Exporter en ZIP** : un seul fichier ZIP qui contient tous les certificats.
- **PDF séparés** : un téléchargement par étudiant. Le navigateur peut demander d'autoriser les téléchargements multiples : il faut accepter. Au-delà de 25 étudiants, une confirmation est demandée.
- Sous Microsoft Edge, les deux modes fonctionnent ; si le ZIP est bloqué, il faut utiliser « PDF séparés ».
- Les fichiers sont nommés avec l'email de l'étudiant (sinon prenom_nom). Les doublons reçoivent un suffixe _2, _3…
- Le bouton « Arrêter » interrompt une génération en cours. Une barre de progression indique l'avancement.
- Chaque export est enregistré dans l'historique : type, modèle, police, liste des étudiants, admin et date.
- Le modèle, le CSV et les réglages sont conservés quand on va sur le Dashboard puis qu'on revient, mais pas si on recharge la page.

## Guide pour les étudiants
- Dans la barre de navigation, le bouton « Guide pour les étudiants » télécharge le guide PDF destiné aux étudiants (`Guide-authentification-CrossKnowledge.pdf`, guide d’authentification CrossKnowledge), à leur transmettre. Tous les admins y ont accès.
- Si le message « Le guide des étudiants n'est pas encore disponible » s'affiche, le fichier n'a pas encore été ajouté au site : contacter le super administrateur.

## Dashboard (super admin uniquement)
Menu « Dashboard », avec 4 onglets :
- **Statistiques** : nombre de lots générés, de certificats, d'étudiants distincts et d'administrateurs, plus les derniers exports.
- **Étudiants** : tous les certificats générés, avec recherche (nom, prénom, email, admin, modèle) et export CSV. On peut filtrer par lot en cliquant sur un numéro de lot.
- **Historique des exports** : un lot par export (ZIP, PDF séparés ou PDF unitaire), avec export CSV.
- **Administrateurs** : la liste des comptes, avec export CSV.
Les exports CSV sont en UTF-8, au séparateur « ; », et s'ouvrent directement dans Excel.

## Gestion des administrateurs (super admin uniquement)
Menu « Admins », puis « + Nouvel admin ». Deux modes au choix :
1. **Envoyer une invitation** (mode par défaut) : saisir l'email de la personne (nom facultatif). Elle reçoit un lien valable 7 jours et crée elle-même son compte (prénom, nom, email, mot de passe), puis elle est connectée directement. Elle n'a pas besoin de choisir de nom d'utilisateur : il est créé automatiquement à partir de l'email, et elle se connecte avec son email. Après l'envoi, un bouton « Copier le lien » permet de transmettre le lien soi-même si l'email n'arrive pas.
2. **Définir le mot de passe** : saisir le nom d'utilisateur, le nom complet, l'email et un mot de passe temporaire. L'admin devra le changer à sa première connexion. On peut cocher l'envoi d'un email de bienvenue, qui contient le lien du site et l'identifiant, mais jamais le mot de passe : il faut le communiquer soi-même.
- **Invitations en attente** : la liste sous le tableau des admins. « Renvoyer » crée un nouveau lien (l'ancien ne fonctionne plus) ; « Annuler » désactive le lien.
- Dans le tableau des admins : « Modifier » (nom d'utilisateur, nom, email), « Mot de passe » (définit un nouveau mot de passe temporaire et déconnecte l'admin), « Supprimer ». L'historique d'un admin supprimé est conservé. Le super admin ne peut pas être supprimé, et on ne peut pas supprimer son propre compte.
- Un admin normal ne voit ni le Dashboard ni le menu Admins.

## Problèmes fréquents
- **« Serveur injoignable »** : le serveur se réveille ; patienter 1 à 2 minutes puis réessayer.
- **Session expirée** : se reconnecter (la session dure 8 heures).
- **Email non reçu** (bienvenue, invitation, mot de passe oublié) : regarder dans les indésirables. Pour une invitation, le super admin peut copier le lien et l'envoyer autrement.
- **CSV refusé** : vérifier les en-têtes `nom;prenom;email`.
- **Le nom est mal placé** : cliquer de nouveau sur l'aperçu à l'endroit voulu ; ajuster la taille si besoin.
- **Les accents s'affichent mal dans Excel** : utiliser l'exemple CSV fourni, en UTF-8.
- Pour toute autre question, s'adresser au super administrateur.
