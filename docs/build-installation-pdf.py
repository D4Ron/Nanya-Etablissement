"""
Builds docs/Nanya-Etablissement-Installation.pdf, the installation guide of Nanya Établissement
on a VPS (one Linux server, Docker).

Kapi Consult conventions: structure of the company's "Fiche de déploiement" (Git repositories,
technologies and versions, procedure, configuration files, database and accounts, prerequisites
and ports, points of attention), written in French for a reader with server access but no
knowledge of the code, saying why whenever the why changes what to do, with a check before
going live and an appendix listing every setting.

Regenerate it when the procedure changes, rather than editing the PDF:

    python docs/build-installation-pdf.py
"""

import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from pdfstyle import CONTENT_W, C, P, Spacer, bullets, build, callout, code, cover, section, steps, table, tip  # noqa: E402

DATE = "21 décembre 2026"
TITLE = "Nanya Établissement — Installation"
REPO = "https://github.com/D4Ron/Nanya-Etablissement.git"
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "Nanya-Etablissement-Installation.pdf")

story = cover(TITLE, f"Installation sur un serveur VPS · Guide de déploiement · {DATE}")

story.append(P(
    "Ce document s'adresse à la personne qui installe Nanya Établissement sur un serveur. Il suppose un accès "
    "administrateur (root ou sudo) à un serveur Linux et à la zone DNS du domaine, et <b>aucune connaissance du "
    "code</b>. Chaque étape dit ce qu'il faut faire et, quand cela change la décision, pourquoi."))
story.append(P(
    "Nanya Établissement est une seule application : le serveur (API) et l'application web (bureau, espace "
    "enseignant, espace famille, pré-inscription en ligne) tournent dans le même service. Un serveur héberge "
    "tout le groupe scolaire : chaque établissement a ses données séparées, ses rôles et ses modules. Cette "
    f"version remplace l'ancienne version Laravel du même dépôt ; elle n'en reprend pas la base de données."))
story.append(P(
    f"Le manuel d'utilisation ({C('docs/Nanya-Etablissement-Manuel-utilisateur.pdf')}) prend le relais une "
    "fois l'installation faite."))

# 1 -------------------------------------------------------------------------------------
story += section("1. Dépôt Git")
story.append(table([
    ["Composant", "Dépôt", "Branche"],
    ["Serveur, application web, déploiement (un seul projet)", f"<b>{REPO}</b>", "main"],
], [175, 250, CONTENT_W - 425]))
story.append(P(
    f"Les fichiers d'installation sont dans le dossier {C('deploy/')} : {C('docker-compose.yml')} (les services), "
    f"{C('.env.example')} (tous les réglages, commentés) et {C('backup.sh')} (sauvegardes)."))

# 2 -------------------------------------------------------------------------------------
story += section("2. Technologies et versions")
story.append(table([
    ["Élément", "Version", "Rôle"],
    ["Ubuntu Server (conseillé)", "24.04 LTS", "Système du serveur. Toute distribution qui fait tourner Docker convient."],
    ["Docker Engine et Docker Compose", "Engine 24 ou plus, Compose v2", "Fait tourner tous les services ; rien d'autre à installer."],
    ["Java (Eclipse Temurin)", "17", "Dans l'image de l'application, pas sur le serveur."],
    ["Spring Boot", "4.2", "Serveur de l'application. Les migrations de base (Flyway) passent au démarrage."],
    ["PostgreSQL", "16", "Base de données, dans un conteneur, avec un volume dédié."],
    ["Caddy", "2", "HTTPS : obtient et renouvelle seul le certificat Let's Encrypt."],
    ["rclone", "1", "Copie des sauvegardes hors du serveur (facultatif mais conseillé)."],
], [150, 115, CONTENT_W - 265]))

# 3 -------------------------------------------------------------------------------------
story += section("3. Prérequis du serveur et ports")
story.append(table([
    ["Besoin", "Détail"],
    ["Serveur", "2 vCPU, 4 Go de RAM, 40 Go de disque SSD : de quoi servir plusieurs milliers d'élèves. "
                "La construction de l'image demande environ 2 Go de RAM libre."],
    ["Nom de domaine", "Par exemple ecole.example.tg, avec un enregistrement DNS <b>A</b> vers l'adresse IP du "
                       "serveur (et AAAA si le serveur a une IPv6). Il doit exister <b>avant</b> le premier démarrage."],
    ["Ports entrants", "22 (SSH), 80 et 443 en TCP, 443 en UDP (HTTP/3). Rien d'autre : la base n'est pas exposée."],
    ["Accès sortants", "HTTPS vers Let's Encrypt, Docker Hub, Maven Central (construction), la passerelle SMS, FedaPay (Togo), iHela ou Dalapay (Burundi)."],
    ["Comptes de l'école", "Passerelle SMS (nom d'expéditeur NANYA), compte FedaPay (Togo) ou iHela / Dalapay (Burundi) pour le paiement en ligne, "
                           "stockage externe pour les sauvegardes. Chacun est facultatif au démarrage."],
], [105, CONTENT_W - 105]))
story.append(callout(
    "Le port 80 doit rester ouvert",
    "Let's Encrypt vérifie le domaine par le port 80 avant de délivrer le certificat, puis à chaque "
    "renouvellement (tous les 60 jours environ). Fermer le port 80 fait expirer le HTTPS trois mois plus tard."))

# 4 -------------------------------------------------------------------------------------
story += section("4. Procédure d'installation")
story.append(code(
    "sudo apt update && sudo apt upgrade -y",
    "sudo apt install -y git openssl ufw",
    "sudo ufw allow OpenSSH && sudo ufw allow 80/tcp && sudo ufw allow 443",
    "sudo ufw enable",
    heading="4.1 Préparer le serveur"))
story.append(P(
    "Installez ensuite Docker Engine et le plugin Compose en suivant la page officielle "
    "<b>docs.docker.com/engine/install/ubuntu</b> (dépôt apt de Docker). Vérifiez :"))
story.append(code("docker --version", "docker compose version"))
story.append(code(
    "sudo mkdir -p /opt/nanya && sudo chown $USER /opt/nanya",
    f"git clone {REPO} /opt/nanya",
    "cd /opt/nanya/deploy",
    "cp .env.example .env",
    "chmod 600 .env",
    heading="4.2 Récupérer le projet"))
story.append(P("4.3 Remplir le fichier .env", "h3"))
story.append(P(
    f"Ouvrez {C('/opt/nanya/deploy/.env')} (par exemple avec {C('nano .env')}) et remplissez au minimum les "
    "réglages obligatoires. Générez les trois secrets avec ces commandes et collez chaque résultat :"))
story.append(code(
    "openssl rand -hex 24          # pour DB_PASSWORD",
    "openssl rand -base64 48       # pour JWT_SECRET",
    "openssl rand -hex 24          # pour REPLICATION_PASSWORD"))
story.append(table([
    ["Réglage", "Valeur"],
    ["<b>APP_DOMAIN</b>", "Le domaine, sans https:// (ecole.example.tg)."],
    ["<b>DB_PASSWORD</b>", "Le premier secret généré."],
    ["<b>JWT_SECRET</b>", "Le second secret généré."],
    ["<b>REPLICATION_PASSWORD</b>", "Le troisième (lettres et chiffres seulement) : la base de secours s'en sert pour copier la base (chap. 8.2)."],
    ["<b>NANYA_ADMIN_EMAIL</b>", "L'e-mail du premier super administrateur."],
    ["<b>NANYA_ADMIN_PASSWORD</b>", "Son mot de passe provisoire (8 caractères au moins), à changer à la première connexion."],
], [150, CONTENT_W - 150]))
story.append(P("Les autres réglages (SMS, paiement en ligne, sauvegardes externes) sont décrits dans l'annexe ; ils peuvent attendre."))
story.append(code(
    "cd /opt/nanya/deploy",
    "docker compose up -d --build",
    "docker compose logs -f app       # Ctrl+C pour quitter",
    heading="4.4 Démarrer"))
story.append(P(
    "La première construction prend 5 à 10 minutes. L'application est prête quand le journal affiche "
    f"{C('Started NanyaEtablissementApplication')} et {C('Group administrator ... created')}. Vérifiez ensuite :"))
story.append(code(
    "docker compose ps                # app, db, db-standby, caddy, backup, offsite : Up",
    "curl -s https://ecole.example.tg/actuator/health     # {\"status\":\"UP\"}"))
story.append(P("4.5 Première connexion", "h3"))
story += steps([
    "Ouvrez https://ecole.example.tg et connectez-vous avec NANYA_ADMIN_EMAIL et NANYA_ADMIN_PASSWORD.",
    "Choisissez votre mot de passe définitif (l'application l'exige).",
    f"Supprimez les lignes {C('NANYA_ADMIN_EMAIL')} et {C('NANYA_ADMIN_PASSWORD')} du fichier .env : elles ne "
    "servent plus (elles sont ignorées dès qu'un administrateur existe) et un mot de passe n'a rien à faire dans un fichier.",
    "Créez les établissements, puis donnez l'accès Direction à chaque directeur : manuel d'utilisation, chapitre 2.",
])

# 5 -------------------------------------------------------------------------------------
story += section("5. Fichiers de configuration et données")
story.append(table([
    ["Élément", "Emplacement", "Contenu"],
    ["Réglages", "/opt/nanya/deploy/.env", "Secrets et réglages de l'installation. Jamais dans Git, jamais envoyé par e-mail ou messagerie."],
    ["Services", "deploy/docker-compose.yml", "Application, base, Caddy, sauvegardes. Ne pas modifier : les réglages passent par .env."],
    ["Base de données", "volume Docker nanya_db", "Toutes les données. Supprimer ce volume supprime l'école."],
    ["Fichiers envoyés", "volume Docker nanya_uploads", "Imports et documents."],
    ["Certificats", "volume Docker nanya_caddy_data", "Certificat HTTPS ; recréé seul s'il disparaît."],
    ["Sauvegardes", "/opt/nanya/deploy/backups", "Une sauvegarde par nuit, gardée 14 jours (chapitre 8)."],
], [85, 145, CONTENT_W - 230]))

# 6 -------------------------------------------------------------------------------------
story += section("6. Base de données, comptes et édition")
story += bullets([
    "La base PostgreSQL est créée au premier démarrage avec l'utilisateur <b>nanya</b> et le mot de passe "
    "DB_PASSWORD. Les tables sont créées et mises à jour par l'application elle-même à chaque démarrage.",
    "<b>Aucun compte de démonstration</b> en production : le seul compte au départ est le super administrateur "
    "créé depuis .env. Les autres comptes se créent dans l'application, avec un mot de passe provisoire à changer.",
    f"<b>Édition</b> : {C('NANYA_EDITION=ETABLISSEMENT')} installe les modules Administration et apprenants, "
    "Pédagogie, Finances, Université, Préscolaire et Badges. Chaque établissement active ensuite ceux dont il a "
    "besoin, dans l'application (Établissements et modules). Badges et contrôle d'accès reste désactivé dans un "
    "nouvel établissement jusqu'à ce que la direction l'active.",
    f"Pour retirer un module de toute l'installation : {C('NANYA_MODULES_REMOVE=UNIVERSITY')} par exemple, puis "
    f"{C('docker compose up -d')}. Ses écrans disparaissent ; ses données restent en base.",
])
story.append(callout(
    "DB_PASSWORD ne se change pas dans .env après l'installation",
    "PostgreSQL ne lit ce mot de passe qu'à la création de la base. Le changer ensuite dans .env empêche "
    "l'application de se connecter. Pour le changer : d'abord dans la base (docker compose exec db psql -U nanya "
    "-c \"ALTER USER nanya PASSWORD '...'\"), puis dans .env, puis docker compose up -d."))
story.append(callout(
    "Changer JWT_SECRET déconnecte tout le monde",
    "Toutes les sessions ouvertes deviennent invalides et chacun doit se reconnecter. À faire seulement si le "
    "secret a fuité."))

# 7 -------------------------------------------------------------------------------------
story += section("7. SMS et paiement en ligne")
story.append(P("7.1 SMS", "h3"))
story.append(P(
    "Les SMS partent pour les absences, les notes publiées, les relances d'échéances et les codes de création "
    "d'accès des parents. La "
    f"passerelle doit accepter un appel POST en JSON {C('{\"to\", \"message\", \"sender\"}')} avec un en-tête "
    f"{C('Authorization: Bearer <jeton>')} : c'est le cas de la plupart des agrégateurs. Renseignez "
    f"{C('NANYA_SMS_URL')}, {C('NANYA_SMS_TOKEN')} et {C('NANYA_SMS_SENDER')}, puis {C('docker compose up -d')}. "
    "Sans URL, les SMS sont seulement écrits dans le journal : pratique pour un essai, mais les parents ne "
    "peuvent pas créer leur accès."))
story.append(callout(
    "Passerelle avec un autre format",
    "Si le fournisseur choisi attend d'autres noms de champs ou une autre authentification, il faut une petite "
    "adaptation dans le code (classe Gateways) : à demander au développeur avant de signer avec ce fournisseur."))
story.append(P("7.2 Paiement en ligne (FedaPay au Togo ; iHela ou Dalapay au Burundi)", "h3"))
story.append(P("<b>Togo (XOF) : FedaPay, Mobile Money.</b>"))
story += steps([
    f"Créez le compte FedaPay et prenez les clés <b>sandbox</b> ; {C('NANYA_FEDAPAY_ENVIRONMENT=sandbox')}.",
    f"Dans FedaPay, ajoutez un webhook vers {C('https://ecole.example.tg/api/payments/webhooks/fedapay')} et "
    f"copiez son secret dans {C('NANYA_FEDAPAY_WEBHOOK_SECRET')}. La clé secrète va dans {C('NANYA_FEDAPAY_SECRET_KEY')}.",
    f"{C('docker compose up -d')}, puis payez une facture de test depuis un compte parent avec les numéros de test "
    "FedaPay : le paiement et le reçu doivent apparaître sur la facture.",
    f"Alors seulement, clés <b>live</b> et {C('NANYA_FEDAPAY_ENVIRONMENT=live')}.",
])
story.append(P("<b>Burundi (BIF) : iHela ou Dalapay (Lumicash).</b>"))
story.append(P(
    "Aucun opérateur burundais (Lumicash, Ecocash) ne publie d'API ouverte aux écoles : il faut passer soit par "
    "<b>iHela</b>, passerelle burundaise (compte iHela du parent et banques partenaires), soit par <b>Dalapay</b>, "
    "agrégateur qui envoie la demande de paiement sur le téléphone Lumicash du parent. Les deux demandent un contrat "
    "marchand. Remplissez les clés d'<b>un seul</b> des deux ; si les deux sont remplies, iHela est proposé."))
story.append(table([
    ["", "iHela", "Dalapay (Lumicash)"],
    ["Le parent paie avec", "Son compte iHela ou sa banque partenaire, sur la page iHela ou dans l'application.",
     "Lumicash : SMS de demande, puis validation par *163# et le code secret."],
    ["Clés (.env)", f"{C('NANYA_IHELA_CLIENT_ID')}, {C('NANYA_IHELA_CLIENT_SECRET')}, {C('NANYA_IHELA_ENVIRONMENT')} (test ou live)",
     f"{C('NANYA_DALAPAY_PUBLIC_ID')}, {C('NANYA_DALAPAY_MERCHANT_ID')}, {C('NANYA_DALAPAY_SECRET_KEY')}, "
     f"{C('NANYA_DALAPAY_PROVIDER_ID')} (2195 = Lumicash, 14 = simulateur)"],
    ["Avis de paiement", f"Adresse à donner à iHela : voir sous le tableau ; CLE est {C('NANYA_IHELA_WEBHOOK_KEY')} "
     "(openssl rand -hex 24).",
     "Rien à faire : l'adresse est envoyée avec chaque paiement ; les avis sont signés avec la clé secrète."],
    ["Montants", "Selon le contrat iHela.", "1 000 à 1 000 000 FBu par paiement (barème Dalapay)."],
], [80, (CONTENT_W - 80) / 2, (CONTENT_W - 80) / 2]))
story.append(P(f"Adresse des avis iHela : {C('https://ecole.example.bi/api/payments/webhooks/ihela/CLE')}"))
story += steps([
    "Signez avec le fournisseur et demandez les clés de test (iHela : environnement test ; Dalapay : simulateur, "
    f"{C('NANYA_DALAPAY_PROVIDER_ID=14')}).",
    f"Remplissez les réglages ci-dessus, {C('docker compose up -d')}, puis payez une petite facture depuis un "
    "compte parent d'un établissement au Burundi.",
    "Passez aux clés de production (iHela : environnement live et accès VPN demandé par iHela ; Dalapay : "
    f"{C('NANYA_DALAPAY_PROVIDER_ID=2195')}), puis faites un vrai paiement de 1 000 FBu.",
])
story.append(P(
    "Un paiement n'est enregistré qu'après confirmation par le fournisseur : la page de retour seule ne peut rien "
    "enregistrer, et chaque avis reçu est revérifié auprès du fournisseur avant le reçu. Un avis reçu deux fois ne "
    "crée qu'un reçu. Sans clés, le bouton « Payer » n'apparaît pas : les parents paient à la caisse ou à la banque."))
story.append(callout(
    "À tester avant tout usage réel",
    "Les intégrations FedaPay, iHela et Dalapay suivent la documentation des fournisseurs mais n'ont pas encore été "
    "essayées contre leurs vrais services. Le paiement de test ci-dessus est obligatoire avant d'ouvrir le paiement "
    "aux parents. iHela ne publie pas le format de ses avis : si un paiement reste « en attente », l'espace famille "
    "le revérifie auprès d'iHela quand le parent rouvre la page."))

story.append(P("7.3 Scanners de badges (optionnel)", "h3"))
story.append(P(
    "Les lecteurs USB ou Bluetooth et la caméra d'une tablette fonctionnent dans le navigateur, sans rien installer. "
    "Un <b>lecteur fixe</b> (lecteur à vision, portique, tourniquet) appelle directement le serveur. Dans "
    "l'application, Entrées, Badges et scanners, <b>Ajouter un scanner</b> donne sa clé, affichée une seule fois. "
    "Le serveur n'en garde que l'empreinte : une clé perdue se remplace en supprimant le scanner et en le recréant."))
story.append(code(
    "POST https://ecole.example.tg/api/access/device/scan",
    "X-Device-Key: <clé du scanner>",
    "Content-Type: application/json",
    "",
    "{\"code\": \"<texte lu dans le QR code>\"}",
    "",
    "Réponse : {\"decision\": \"ALLOWED\" ou \"DENIED\", \"open\": true ou false,",
    "           \"level\": \"GREEN\", \"YELLOW\" ou \"RED\", \"title\", \"message\", \"student\", ...}",
    heading="Ce que l'installateur du lecteur doit programmer"))
story += bullets([
    f"Le lecteur ouvre la porte quand {C('open')} vaut true. Une clé inconnue ou supprimée reçoit une erreur 404.",
    "Rien à ouvrir dans le pare-feu : le lecteur passe par HTTPS (port 443) comme un navigateur. Il lui faut un "
    "accès Internet et une horloge à l'heure.",
    "Prévoir ce que fait le portique sans réseau (ouvert ou fermé) : c'est un choix de sécurité de l'école.",
])

# 8 -------------------------------------------------------------------------------------
story += section("8. Sauvegardes, base de secours et restauration")
story.append(P("8.1 Sauvegardes de chaque nuit", "h3"))
story.append(P(
    f"Le service {C('backup')} fait chaque nuit (vers 2 h UTC, réglable par {C('BACKUP_HOUR')}) une copie de la "
    f"base ({C('nanya-AAAAMMJJ-HHMM.dump')}) et des fichiers envoyés ({C('files-AAAAMMJJ-HHMM.tar.gz')}) dans "
    f"{C('deploy/backups')}, gardées 14 jours. Le service {C('offsite')} les copie chaque heure hors du serveur "
    f"si les réglages {C('RCLONE_CONFIG_OFFSITE_*')} sont remplis (exemple pour un bucket S3 dans .env.example)."))
story.append(callout(
    "Une sauvegarde restée sur le serveur ne protège de rien",
    "Si le serveur est perdu, ses sauvegardes le sont aussi. Configurez la copie externe avant d'y mettre de "
    "vraies données, et vérifiez chaque semaine que de nouveaux fichiers y arrivent."))
story.append(code("docker compose exec backup sh /backup.sh now", heading="Sauvegarde immédiate (avant une mise à jour)"))
story.append(code(
    "docker compose stop app",
    "docker compose exec backup pg_restore -h db -U nanya -d nanya --clean --if-exists \\",
    "    /backups/nanya-AAAAMMJJ-HHMM.dump",
    "docker compose run --rm -v nanya_uploads:/restore --entrypoint sh backup \\",
    "    -c \"tar -xzf /backups/files-AAAAMMJJ-HHMM.tar.gz -C /restore\"",
    "docker compose start app",
    heading="Restaurer"))
story.append(tip(
    "Essayer la restauration une fois par trimestre",
    "Sur une autre machine ou un serveur de test : une sauvegarde jamais restaurée n'est qu'un espoir."))

story.append(P("8.2 Base de données de secours", "h3"))
story.append(P(
    f"Le service {C('db-standby')} est une <b>copie vivante</b> de la base : il la recopie au premier démarrage, "
    "puis reçoit chaque modification en continu (réplication PostgreSQL), avec quelques secondes de retard au plus. "
    "Il ne fait que lire. L'application connaît les deux bases : si la base principale ne répond plus, elle lit "
    "sur la copie, les écrans restent consultables et les enregistrements sont refusés avec un message clair "
    "(l'appel et les notes saisis dans l'application web attendent sur l'appareil et partent plus tard). "
    "Les sauvegardes de la nuit utilisent aussi la copie si la base principale est arrêtée. Pendant ce temps, les "
    "personnes déjà connectées continuent, mais une nouvelle connexion (qui note l'heure de connexion) et un "
    "redémarrage de l'application demandent une base qui écrit : réparez la base principale ou basculez."))
story.append(code(
    "docker compose exec db psql -U nanya -d nanya -c \\",
    "    \"select state, replay_lag from pg_stat_replication\"      # state = streaming",
    heading="Vérifier que la copie suit"))
story.append(P(
    "<b>Si la base principale est perdue</b> (disque, corruption), la copie devient la base principale :"))
story.append(code("cd /opt/nanya/deploy && sh promote-standby.sh", heading="Basculer sur la base de secours"))
story.append(P(
    "Le script arrête l'ancienne base, promeut la copie et note la bascule dans "
    f"{C('deploy/standby/state/promoted')}. L'application retrouve la base d'elle-même en une minute environ "
    f"({C('docker compose restart app')} pour aller plus vite). Ensuite, l'ancienne base <b>refuse de démarrer</b> : "
    "deux bases principales recevraient chacune des données différentes."))
story.append(P("<b>Revenir à la normale</b> (une fois la cause réparée), pendant une heure calme :"))
story += steps([
    f"{C('docker compose stop app')} (plus aucune écriture), puis sauvegarde de la copie promue : "
    f"{C('docker compose exec -T db-standby pg_dump -U nanya -d nanya -Fc > backups/bascule.dump')}.",
    f"Supprimez l'ancienne base et sa marque : {C('docker compose rm -sf db')}, "
    f"{C('docker volume rm nanya_db')} et {C('rm standby/state/promoted')}.",
    f"{C('docker compose up -d db')}, attendez « healthy » ({C('docker compose ps db')}), puis restaurez : "
    f"{C('docker compose exec -T db pg_restore -U nanya -d nanya --no-owner < backups/bascule.dump')}.",
    f"Recréez la copie : {C('docker compose rm -sf db-standby')}, {C('docker volume rm nanya_db_standby')}, "
    f"{C('docker compose up -d')}. Vérifiez « streaming » comme ci-dessus.",
])
story.append(callout(
    "Ce que la base de secours ne remplace pas",
    "Sur le même serveur, elle protège d'une base abîmée, pas de la perte du serveur : gardez la copie externe "
    "des sauvegardes (8.1). Pour se protéger de la perte du serveur, faites tourner db-standby sur un second "
    "serveur (PRIMARY_HOST = adresse du premier, port 5432 ouvert à ce seul serveur). Une erreur de saisie est "
    "aussi copiée sur la base de secours : seule une sauvegarde permet de revenir en arrière. "
    "Prévoyez le double d'espace disque pour la base (40 Go suffisent pour plusieurs milliers d'élèves).",
    ))
story.append(tip(
    "Serveur installé avant la base de secours",
    f"Ajoutez REPLICATION_PASSWORD à .env, puis {C('docker compose up -d')} et "
    f"{C('docker compose exec db sh /standby/primary-setup.sh')} : la copie démarre seule ensuite."))

# 9 -------------------------------------------------------------------------------------
story += section("9. Mises à jour et surveillance")
story.append(code(
    "cd /opt/nanya/deploy",
    "docker compose exec backup sh /backup.sh now",
    "git pull",
    "docker compose up -d --build",
    heading="Mettre à jour"))
story.append(P("Les changements de base passent seuls au démarrage. L'application est indisponible environ une minute."))
story.append(P("Surveiller", "h3"))
story += bullets([
    f"{C('https://ecole.example.tg/actuator/health')} répond {C('{\"status\":\"UP\"}')} quand l'application et la "
    "base vont bien : à mettre dans un service de surveillance gratuit (UptimeRobot, Better Stack) qui alerte par SMS ou e-mail.",
    f"{C('docker compose ps')} : tous les services « Up », app et db « healthy ».",
    f"Erreurs : {C('docker compose logs --since 24h app | grep -i error')}.",
    f"Sauvegardes : {C('docker compose logs --since 48h backup offsite')} doit montrer « backup: database ok » "
    "et « offsite ok », jamais « FAILED ».",
    f"Disque : {C('df -h /')} doit garder au moins 20 % de libre.",
])

# 10 ------------------------------------------------------------------------------------
story += section("10. Points d'attention")
story += bullets([
    "<b>Secrets</b> : .env reste sur le serveur (droits 600). Ne jamais le copier dans Git, un e-mail ou WhatsApp.",
    "<b>Heure</b> : le serveur travaille en UTC, comme Lomé ; à Bujumbura (UTC+2), les sauvegardes de 2 h UTC "
    "partent à 4 h locales.",
    "<b>Mot de passe oublié</b> : pas d'e-mail ; la direction donne un mot de passe provisoire depuis l'application.",
    "<b>Ne pas ouvrir le port 8080</b> ni celui de la base : tout passe par Caddy en HTTPS.",
    f"<b>Supprimer des volumes</b> ({C('docker compose down -v')}) efface toutes les données : jamais en production.",
])
story.append(P("Vérification avant la mise en service", "h3"))
story.append(table([
    ["Vérifier", "Comment"],
    ["HTTPS valide", "Le navigateur affiche le cadenas sur https://ecole.example.tg."],
    ["Application installable", "Sur un téléphone Android avec Chrome : Installer l'application ajoute l'icône Nanya (il faut le HTTPS)."],
    ["Administrateur", "Connexion possible, mot de passe changé, lignes NANYA_ADMIN_* retirées de .env."],
    ["SMS", "Créer l'accès d'un parent de test : le code arrive par SMS."],
    ["Sauvegardes", "Après une nuit : fichiers dans deploy/backups et dans le stockage externe."],
    ["Restauration", "Une restauration faite une fois, sur une autre machine."],
    ["Base de secours", "pg_stat_replication indique « streaming » (chap. 8.2)."],
    ["Paiement en ligne", "Un paiement de test de bout en bout (si FedaPay, iHela ou Dalapay est utilisé)."],
    ["Badges", "Si le module est utilisé : une carte imprimée passe au lecteur de l'accueil et au scanner fixe."],
    ["Surveillance", "/actuator/health ajouté à un service d'alerte."],
], [110, CONTENT_W - 110]))

# Annexe --------------------------------------------------------------------------------
story += section("Annexe — Tous les réglages du fichier .env")
story.append(table([
    ["Réglage", "Rôle", "Valeur conseillée"],
    ["<b>APP_DOMAIN</b>", "Adresse de l'application.", "Obligatoire. ecole.example.tg"],
    ["<b>DB_PASSWORD</b>", "Mot de passe de la base.", "Obligatoire. openssl rand -hex 24. Ne plus le changer ensuite (chap. 6)."],
    ["<b>REPLICATION_PASSWORD</b>", "Copie de la base vers la base de secours.", "Obligatoire. openssl rand -hex 24 (lettres et chiffres)."],
    ["<b>JWT_SECRET</b>", "Signe les connexions.", "Obligatoire. openssl rand -base64 48."],
    ["<b>SESSION_REMEMBER_DAYS</b>", "Durée de « Rester connecté », en jours.", "Vide : 30. Prolongée tant que l'appareil est utilisé en ligne."],
    ["<b>NANYA_ADMIN_EMAIL</b> / <b>NANYA_ADMIN_PASSWORD</b>", "Premier super administrateur.", "Au premier démarrage seulement, puis supprimer."],
    ["<b>NANYA_EDITION</b>", "Modules installés.", "ETABLISSEMENT."],
    ["<b>NANYA_MODULES_ADD</b> / <b>NANYA_MODULES_REMOVE</b>", "Ajuster les modules.", "Vides. Liste séparée par des virgules (UNIVERSITY, PRESCHOOL...)."],
    ["<b>NANYA_SMS_URL</b> / <b>NANYA_SMS_TOKEN</b>", "Passerelle SMS.", "Celles du fournisseur. Vide : pas d'envoi."],
    ["<b>NANYA_SMS_SENDER</b>", "Nom d'expéditeur.", "NANYA (à faire enregistrer chez le fournisseur)."],
    ["<b>NANYA_FEDAPAY_SECRET_KEY</b>", "Paiement en ligne.", "Vide : pas de paiement en ligne."],
    ["<b>NANYA_FEDAPAY_WEBHOOK_SECRET</b>", "Vérifie les avis de FedaPay.", "Celui du webhook (chap. 7.2)."],
    ["<b>NANYA_FEDAPAY_ENVIRONMENT</b>", "sandbox ou live.", "sandbox, puis live après le test."],
    ["<b>NANYA_IHELA_CLIENT_ID</b> / <b>NANYA_IHELA_CLIENT_SECRET</b>", "Paiement en ligne au Burundi par iHela.", "Vides : pas d'iHela (chap. 7.2)."],
    ["<b>NANYA_IHELA_ENVIRONMENT</b> / <b>NANYA_IHELA_WEBHOOK_KEY</b>", "test ou live ; clé de l'adresse des avis.", "test, puis live ; openssl rand -hex 24."],
    ["<b>NANYA_DALAPAY_PUBLIC_ID</b> / <b>_MERCHANT_ID</b> / <b>_SECRET_KEY</b>", "Paiement Lumicash au Burundi par Dalapay.", "Vides : pas de Dalapay (chap. 7.2)."],
    ["<b>NANYA_DALAPAY_PROVIDER_ID</b>", "Opérateur chez Dalapay.", "14 (simulateur) pour l'essai, puis 2195 (Lumicash)."],
    ["<b>BACKUP_HOUR</b> / <b>BACKUP_KEEP_DAYS</b>", "Heure (UTC) et durée des sauvegardes.", "2 et 14."],
    ["<b>RCLONE_CONFIG_OFFSITE_*</b>, <b>OFFSITE_PATH</b>", "Stockage externe des sauvegardes.", "Voir l'exemple dans .env.example."],
], [170, 135, CONTENT_W - 305]))
story.append(Spacer(1, 10))
story.append(P(
    f"Dépôt : {REPO} · Guide généré par docs/build-installation-pdf.py : le modifier et le relancer quand la "
    "procédure change, plutôt que de corriger le PDF à la main.", "foot"))

if __name__ == "__main__":
    build(OUT, story, TITLE, "Installation de Nanya Établissement sur un VPS", f"{TITLE} · {DATE}")
