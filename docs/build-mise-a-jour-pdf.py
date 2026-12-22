"""
Builds docs/Nanya-Etablissement-Mise-a-jour-deploiement.pdf: the changes to make on a server that
already runs Nanya Établissement to deploy the December 2026 version, above all for the online
payment APIs (FedaPay, iHela, Dalapay), plus the backup database and offline use.

The installation guide covers a new server; this one covers an existing one. Regenerate it rather
than editing the PDF:

    python docs/build-mise-a-jour-pdf.py
"""

import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from pdfstyle import CONTENT_W, C, P, bullets, build, callout, code, cover, section, steps, table, tip  # noqa: E402

DATE = "21 décembre 2026"
TITLE = "Nanya Établissement — Modifications de déploiement"
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "Nanya-Etablissement-Mise-a-jour-deploiement.pdf")

story = cover(TITLE, f"Mettre à jour un serveur déjà installé · Paiement en ligne · Base de secours · {DATE}")

story.append(P(
    "Ce document s'adresse à la personne qui gère un serveur où Nanya Établissement tourne déjà. Il liste ce qu'il "
    "faut changer sur ce serveur pour la version de décembre 2026, <b>en premier lieu pour le paiement en ligne</b>. "
    f"Pour un serveur neuf, suivez plutôt le guide d'installation ({C('Nanya-Etablissement-Installation.pdf')}), qui "
    "contient déjà tout cela. Les démarches auprès des fournisseurs de paiement (contrats, clés, essais) sont dans "
    f"{C('Nanya-Etablissement-Paiements-a-faire.pdf')}."))
story.append(table([
    ["Ce qui change", "Effet sur le serveur", "Obligatoire ?"],
    ["Paiement en ligne au Burundi (iHela, Dalapay) et au Togo (FedaPay)",
     "Nouveaux réglages dans .env, adresses d'avis à déclarer, accès réseau sortant, VPN pour iHela.",
     "Non : sans clés, rien ne change."],
    ["Base de données de secours", "Nouveau service db-standby, nouveau secret REPLICATION_PASSWORD, double d'espace disque.",
     "Oui : le démarrage s'arrête sans REPLICATION_PASSWORD."],
    ["Usage hors connexion, administrateurs, rapport de fin d'année",
     "Migrations V9 à V13, appliquées seules au démarrage. Un administrateur n'a plus qu'un établissement : celui qui "
     "en avait plusieurs garde le premier par ordre alphabétique.",
     "Automatique. Si des administrateurs existaient déjà, vérifier leur établissement (Administrateurs, Modifier)."],
], [150, 230, CONTENT_W - 380]))

# 1 -------------------------------------------------------------------------------------
story += section("1. Mettre à jour le serveur")
story += steps([
    f"<b>Sauvegarde immédiate</b> : {C('cd /opt/nanya/deploy && docker compose exec backup sh /backup.sh now')}, "
    "puis vérifiez qu'un nouveau fichier est dans deploy/backups.",
    f"<b>Nouveau code</b> : {C('cd /opt/nanya && git pull')}.",
    "<b>Nouveau secret</b> : ajoutez dans deploy/.env la ligne REPLICATION_PASSWORD avec la valeur de "
    f"{C('openssl rand -hex 24')} (lettres et chiffres seulement). Comparez aussi .env avec .env.example : les "
    "réglages de paiement (chapitre 2) y sont, vides.",
    f"<b>Redémarrage</b> : {C('cd deploy && docker compose up -d --build')}. Les nouvelles tables sont créées par "
    "l'application elle-même.",
    "<b>Autoriser la copie</b> (une seule fois, parce que la base existait avant la base de secours) : "
    f"{C('docker compose exec db sh /standby/primary-setup.sh')}. Le service db-standby fait alors sa première copie "
    f"seul ; suivez-la avec {C('docker compose logs -f db-standby')} jusqu'à « now following the main database ».",
    "<b>Vérifier</b> (chapitre 4).",
])
story.append(callout(
    "Espace disque",
    "La base de secours occupe autant de place que la base, et la base garde jusqu'à 2 Go de modifications pour la "
    f"copie si celle-ci est arrêtée longtemps. Vérifiez avec {C('df -h /')} qu'il reste au moins deux fois la "
    f"taille de la base plus 3 Go ({C('docker system df -v')} donne la taille du volume nanya_db)."))

# 2 -------------------------------------------------------------------------------------
story += section("2. Paiement en ligne : ce qui change sur le serveur")
story.append(P(
    "Chaque fournisseur ne s'active que si ses clés sont remplies dans deploy/.env. Le pays de l'établissement "
    "choisit le fournisseur : un établissement en FBu propose iHela ou Dalapay, un établissement en FCFA propose "
    "FedaPay. Après chaque modification de .env, relancez l'application pour qu'elle relise les clés :"))
story.append(code("cd /opt/nanya/deploy && docker compose up -d app", heading="Relire les réglages"))
story.append(P("2.1 Réglages à ajouter dans deploy/.env", "h3"))
story.append(table([
    ["Fournisseur", "Réglages", "Valeurs"],
    ["FedaPay (Togo)", "NANYA_FEDAPAY_SECRET_KEY<br/>NANYA_FEDAPAY_WEBHOOK_SECRET<br/>NANYA_FEDAPAY_ENVIRONMENT",
     "Clé secrète du tableau de bord ; secret du webhook ; sandbox, puis live."],
    ["iHela (Burundi)", "NANYA_IHELA_CLIENT_ID<br/>NANYA_IHELA_CLIENT_SECRET<br/>NANYA_IHELA_ENVIRONMENT<br/>NANYA_IHELA_WEBHOOK_KEY",
     "Donnés par iHela ; test, puis live ; clé que vous choisissez (openssl rand -hex 24)."],
    ["Dalapay (Burundi)", "NANYA_DALAPAY_PUBLIC_ID<br/>NANYA_DALAPAY_MERCHANT_ID<br/>NANYA_DALAPAY_SECRET_KEY<br/>NANYA_DALAPAY_PROVIDER_ID",
     "Donnés par Dalapay ; 14 (simulateur) pour les essais, puis 2195 (Lumicash)."],
], [90, 190, CONTENT_W - 280]))
story.append(P(
    "Au Burundi, ne remplissez qu'iHela <b>ou</b> Dalapay : si les deux le sont, iHela est proposé. Les clés ne "
    "vont que dans .env sur le serveur (droits 600), jamais dans Git, un e-mail ou une messagerie."))

story.append(P("2.2 Adresses des avis de paiement", "h3"))
story.append(P(
    "Les fournisseurs préviennent le serveur quand un paiement aboutit. Ces adresses sont publiques et servies par "
    "Caddy en HTTPS : le certificat doit être valide et le port 443 ouvert à tous (ne le limitez pas à certaines "
    "adresses IP, sinon les avis n'arrivent pas)."))
story.append(table([
    ["Fournisseur", "Adresse", "À faire"],
    ["FedaPay", "https://DOMAINE/api/payments/webhooks/fedapay", "La déclarer dans FedaPay (Webhooks), en sandbox puis en live."],
    ["iHela", "https://DOMAINE/api/payments/webhooks/ihela/CLE", "La donner à iHela ; CLE = NANYA_IHELA_WEBHOOK_KEY."],
    ["Dalapay", "https://DOMAINE/api/payments/webhooks/dalapay", "Rien : envoyée avec chaque paiement."],
], [70, 215, CONTENT_W - 285]))
story.append(P(
    "Même si un avis se perd, le paiement n'est pas perdu : l'espace famille revérifie un paiement « en attente » "
    "auprès du fournisseur quand le parent rouvre la page."))

story.append(P("2.3 Réseau : connexions sortantes", "h3"))
story.append(P("Le serveur doit pouvoir joindre les fournisseurs. Si un pare-feu filtre les sorties, ouvrez :"))
story.append(table([
    ["Fournisseur", "Adresse", "Port"],
    ["FedaPay", "sandbox-api.fedapay.com (essais), api.fedapay.com (production)", "443"],
    ["iHela, essais", "testproxy.ihela.bi", "<b>8080</b> (souvent fermé par défaut)"],
    ["iHela, production", "api.ihela.bi, oa2.ihela.bi, par le VPN d'iHela", "443"],
    ["Dalapay", "api.dalapay.tech", "443"],
], [90, 260, CONTENT_W - 350]))
story.append(code(
    "docker compose exec app wget -q -T 10 -O /dev/null https://api.dalapay.tech",
    "docker compose exec app wget -q -T 10 -O /dev/null http://testproxy.ihela.bi:8080",
    heading="Tester depuis le conteneur de l'application"))
story.append(P("Une réponse rapide, même une erreur HTTP (404, 401), prouve que la connexion passe ; une attente "
               "de 10 secondes puis « timed out » signale un pare-feu."))

story.append(P("2.4 VPN pour iHela en production", "h3"))
story.append(P(
    "iHela n'ouvre son serveur de production qu'à travers un VPN qu'il fournit avec le contrat. Le VPN s'installe "
    "<b>sur le serveur lui-même</b> (pas dans Docker), avec le technicien d'iHela, en ne faisant passer par le "
    "tunnel que les adresses d'iHela : tout le reste (parents, avis FedaPay et Dalapay, sauvegardes externes) doit "
    "continuer à sortir normalement. Les conteneurs utilisent les routes du serveur, donc l'application passe par "
    "le tunnel sans autre réglage. Faites démarrer le VPN avec le serveur (service systemd) et vérifiez après un "
    f"redémarrage, avec {C('docker compose exec app wget -q -T 10 -O /dev/null https://api.ihela.bi')}."))

story.append(P("2.5 Heure du serveur", "h3"))
story.append(P(
    "Les avis FedaPay portent l'heure d'envoi : un avis qui a plus de 10 minutes d'écart avec l'heure du serveur "
    f"est refusé. Gardez l'heure synchronisée ({C('timedatectl')} doit indiquer « System clock synchronized: yes »)."))

story.append(P("2.6 Passer en production", "h3"))
story += steps([
    "Essais complets avec les clés de test (liste dans le document Paiements à faire, chapitre 6).",
    "Remplacez les clés de test par les clés live ; ENVIRONMENT=live (FedaPay, iHela) ou PROVIDER_ID=2195 "
    "(Dalapay) ; déclarez le webhook live de FedaPay.",
    f"{C('docker compose up -d app')}, puis un vrai paiement de petit montant par un membre du personnel, "
    "retrouvé sur le compte de reversement de l'école.",
])
story.append(callout(
    "Si un paiement échoue",
    f"Regardez le journal : {C('docker compose logs app | grep -i -E \"fedapay|ihela|dalapay\"')}. Une erreur "
    "401 ou 403 vient presque toujours d'une clé mal copiée ou d'un environnement (test/live) qui ne correspond pas "
    "aux clés ; un délai dépassé vient du réseau (2.3) ou du VPN (2.4)."))

# 3 -------------------------------------------------------------------------------------
story += section("3. Base de secours et usage hors connexion")
story += bullets([
    "<b>Base de secours</b> : service db-standby, copie en continu de la base. Si la base principale est perdue, "
    f"{C('sh promote-standby.sh')} fait basculer ; le retour à la normale est au chapitre 8.2 du guide "
    "d'installation. Elle ne remplace pas la copie externe des sauvegardes.",
    "<b>Hors connexion</b> : rien à régler sur le serveur. L'application web enregistre les données sur l'appareil, "
    "les met à jour toutes les 15 minutes quand elle est ouverte, et renvoie les saisies au retour du réseau ; le serveur n'applique chaque envoi "
    "qu'une fois. Il faut le HTTPS (déjà en place) pour que cela marche sur les téléphones.",
    f"<b>Durée de connexion</b> : 30 jours sur les appareils où « Rester connecté » est coché, prolongés à l'usage. "
    f"Pour changer : {C('SESSION_REMEMBER_DAYS')} dans .env (facultatif). Un changement ou une réinitialisation de "
    "mot de passe déconnecte les autres appareils de la personne.",
    f"<b>Ne pas ouvrir</b> le port 5432 de la base ni de la copie : elles ne sont jointes qu'à l'intérieur de "
    "Docker. Exception : une copie sur un second serveur (guide d'installation, 8.2), avec le port ouvert à ce "
    "seul serveur.",
])

# 4 -------------------------------------------------------------------------------------
story += section("4. Vérifications après la mise à jour")
story.append(table([
    ["Vérifier", "Comment", "Attendu"],
    ["Services", C("docker compose ps"), "app, db, db-standby, caddy, backup, offsite : Up."],
    ["Application", C("curl -s https://DOMAINE/actuator/health"), "{\"status\":\"UP\"}"],
    ["Copie de la base", C("docker compose exec db psql -U nanya -d nanya -c \"select state from pg_stat_replication\""), "streaming"],
    ["Paiement", "Un paiement de test depuis un compte parent (si des clés sont remplies).", "Reçu sur la facture."],
    ["Hors connexion", "Sur un téléphone, se connecter, attendre une minute, couper le réseau, fermer et rouvrir l'application.", "L'espace s'ouvre sans mot de passe, bandeau « Hors connexion »."],
    ["Sauvegarde", "Le lendemain : nouveaux fichiers dans deploy/backups et dans le stockage externe.", "Fichiers datés du jour."],
], [80, 250, CONTENT_W - 330]))
story.append(tip(
    "Revenir en arrière",
    "En cas de problème : revenez au code précédent (git checkout de l'ancienne version), restaurez la sauvegarde "
    "faite à l'étape 1 (guide d'installation, chapitre 8.1), puis docker compose up -d --build. La restauration est "
    "indispensable : l'ancienne version refuse de démarrer sur une base qui contient déjà les nouvelles tables. "
    "Ce qui a été saisi depuis la mise à jour est alors perdu : décidez vite."))
story.append(P("Document généré par docs/build-mise-a-jour-pdf.py : le modifier et le relancer plutôt que de "
               "corriger le PDF.", "foot"))

if __name__ == "__main__":
    build(OUT, story, TITLE, "Modifications de déploiement de Nanya Établissement", f"Nanya Établissement · Modifications de déploiement · {DATE}")
