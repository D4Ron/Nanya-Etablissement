"""
Builds docs/Nanya-Etablissement-Paiements-a-faire.pdf: what remains to be done before parents can
pay online with the integrated payment APIs (FedaPay in Togo, iHela and Dalapay/Lumicash in Burundi).

The code is written and tested against simulated providers, but none of the three has been tried
against its real service: each needs a merchant contract and keys first. This document lists, per
provider, who does what, what to obtain, where it goes, how to test it and when to open it to parents.
Same house style as the two manuals (pdfstyle.py). Regenerate it rather than editing the PDF:

    python docs/build-paiements-pdf.py
"""

import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from pdfstyle import CONTENT_W, C, P, Spacer, bullets, build, callout, code, cover, section, steps, table, tip  # noqa: E402

DATE = "21 décembre 2026"
TITLE = "Nanya Établissement — Paiement en ligne : ce qu'il reste à faire"
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "Nanya-Etablissement-Paiements-a-faire.pdf")

story = cover(TITLE, f"FedaPay (Togo) · iHela et Dalapay / Lumicash (Burundi) · Plan d'action · {DATE}")

story.append(P(
    "Trois services de paiement sont intégrés dans Nanya Établissement : <b>FedaPay</b> pour le Mobile Money au Togo "
    "(FCFA), <b>iHela</b> et <b>Dalapay</b> (Lumicash) au Burundi (FBu). Le code est écrit, relu et couvert par des "
    "tests automatiques qui simulent les fournisseurs. Il n'a en revanche <b>jamais été essayé contre les vrais "
    "services</b> : chacun ne donne ses clés qu'après la signature d'un contrat marchand."))
story.append(P(
    "Ce document dit, pour chaque fournisseur, ce qu'il reste à faire, qui s'en charge, où vont les informations "
    "obtenues et comment tout vérifier avant d'ouvrir le paiement aux parents. Tant que les clés ne sont "
    "pas remplies, rien ne change pour l'école : le bouton de paiement n'apparaît pas et les parents paient à la "
    "caisse ou à la banque, comme aujourd'hui. (Document généré par docs/build-paiements-pdf.py : le modifier et "
    "le relancer plutôt que de corriger le PDF.)"))
story.append(table([
    ["Fournisseur", "Pays", "Le parent paie avec", "État"],
    ["FedaPay", "Togo (FCFA)", "Mobile Money (Flooz, T-Money), sur la page FedaPay.", "Code prêt ; jamais testé en sandbox."],
    ["iHela", "Burundi (FBu)", "Son compte iHela ou une banque partenaire.", "Code prêt ; contrat, VPN et clés à obtenir."],
    ["Dalapay", "Burundi (FBu)", "Lumicash : demande reçue sur le téléphone, validée avec le code.", "Code prêt ; contrat et clés à obtenir."],
], [70, 70, 180, CONTENT_W - 320]))
story.append(P(
    "Au Burundi, un seul des deux suffit : si les clés d'iHela et de Dalapay sont toutes remplies, c'est iHela qui "
    "est proposé. Le choix dépend surtout de vos parents : Lumicash est le plus répandu ; iHela convient aux familles "
    "qui ont un compte bancaire."))

story += section("1. Ce qui est déjà fait")
story += bullets([
    "Bouton « Payer par Mobile Money » dans l'espace famille, sur chaque facture qui a un reste dû ; le parent "
    "peut payer tout ou partie de ce reste.",
    "Un paiement n'est enregistré qu'après confirmation par le fournisseur. La page de retour seule ne peut rien "
    "enregistrer, et chaque avis reçu est revérifié auprès du fournisseur avant de créer le reçu.",
    "Un avis reçu deux fois ne crée qu'un reçu (verrou sur la facture pendant l'enregistrement).",
    "Le reçu, la couleur de la facture (vert, jaune, rouge) et l'accès au portail se mettent à jour seuls.",
    "Avis signés : FedaPay (en-tête signé avec le secret du webhook), Dalapay (signature HMAC-SHA512 avec la clé "
    "secrète), iHela (clé secrète dans l'adresse de l'avis, puis revérification).",
    f"Réglages déjà prévus, vides, dans {C('deploy/.env.example')}. Le guide d'installation (chapitre 7.2) explique "
    "chacun d'eux.",
    "Tests automatiques (iHela et Dalapay simulés) : paiement crédité une seule fois malgré des avis répétés, avis "
    "à la signature fausse refusé, avis iHela sans la bonne clé refusé, numéro non burundais refusé, seul le "
    "fournisseur configuré proposé. FedaPay n'a pas encore de test automatique de ce type.",
])

story += section("2. Ce qui est à faire, dans l'ordre")
story.append(table([
    ["", "Étape", "Qui", "Résultat"],
    ["1", "Choisir le fournisseur au Burundi (iHela ou Dalapay) et signer les contrats marchands.", "Direction",
     "Accès à l'espace marchand de chaque fournisseur."],
    ["2", "Obtenir les clés de test et les remplir sur le serveur.", "Technicien", "Paiements de test possibles."],
    ["3", "Faire les essais du chapitre 6 avec les clés de test.", "Technicien et comptabilité", "Procès-verbal d'essai."],
    ["4", "Obtenir les clés de production (et le VPN pour iHela).", "Direction et technicien", "Clés live sur le serveur."],
    ["5", "Faire un vrai petit paiement, le retrouver sur le relevé du fournisseur.", "Comptabilité", "Montant reçu sur le compte de l'école."],
    ["6", "Annoncer le paiement en ligne aux parents.", "Direction", "Premiers paiements des familles."],
], [16, 210, 95, CONTENT_W - 321]))

story += section("3. FedaPay (Togo)")
story.append(P("<b>À obtenir</b> : un compte marchand FedaPay au nom de l'établissement (pièces de l'entreprise, "
               "compte de reversement). Les clés <b>sandbox</b> sont disponibles dès l'ouverture du compte."))
story += steps([
    f"Dans le tableau de bord FedaPay (mode sandbox), copiez la clé secrète dans {C('NANYA_FEDAPAY_SECRET_KEY')} et "
    f"laissez {C('NANYA_FEDAPAY_ENVIRONMENT=sandbox')}.",
    f"Créez un webhook vers {C('https://VOTRE-DOMAINE/api/payments/webhooks/fedapay')} et copiez son secret dans "
    f"{C('NANYA_FEDAPAY_WEBHOOK_SECRET')}.",
    f"{C('docker compose up -d')}, puis payez une facture depuis un compte parent avec les numéros de test FedaPay "
    "(paiement accepté, puis refusé).",
    f"Quand les essais du chapitre 6 sont bons : clés <b>live</b>, webhook live et {C('NANYA_FEDAPAY_ENVIRONMENT=live')}.",
])
story.append(tip("Pourquoi commencer par FedaPay",
                 "C'est le seul des trois qui offre un bac à sable sans contrat : il permet de vérifier tout le "
                 "parcours (bouton, page de paiement, avis, reçu, couleur) avant même d'avoir signé au Burundi."))

story += section("4. iHela (Burundi)")
story.append(P("<b>À obtenir auprès d'iHela</b> (contrat marchand) :"))
story += bullets([
    f"Un <b>client id</b> et un <b>client secret</b> de test, à mettre dans {C('NANYA_IHELA_CLIENT_ID')} et "
    f"{C('NANYA_IHELA_CLIENT_SECRET')}, avec {C('NANYA_IHELA_ENVIRONMENT=test')}. Le serveur de test d'iHela est "
    f"{C('testproxy.ihela.bi:8080')} : vérifiez que le VPS peut l'atteindre.",
    "L'<b>accès VPN</b> qu'iHela demande pour la production : à mettre en place sur le VPS avec leur technicien.",
    "Le format exact de leurs <b>avis de paiement</b> (non publié). Le code n'en a pas besoin pour être sûr, car il "
    "revérifie toujours la facture auprès d'iHela, mais le connaître permet de confirmer l'enregistrement immédiat.",
])
story.append(P("<b>À donner à iHela</b> : l'adresse des avis, avec une clé que vous choisissez."))
story.append(code(
    "openssl rand -hex 24          # à copier dans NANYA_IHELA_WEBHOOK_KEY",
    "https://VOTRE-DOMAINE/api/payments/webhooks/ihela/<NANYA_IHELA_WEBHOOK_KEY>",
    heading="Adresse des avis iHela"))
story.append(P(f"Puis les essais du chapitre 6 ; en production : clés live, {C('NANYA_IHELA_ENVIRONMENT=live')} et VPN actif."))

story += section("5. Dalapay / Lumicash (Burundi)")
story.append(P("<b>À obtenir auprès de Dalapay</b> (contrat marchand) :"))
story += bullets([
    f"Le <b>public id</b>, le <b>merchant id</b> et la <b>clé secrète</b>, à mettre dans {C('NANYA_DALAPAY_PUBLIC_ID')}, "
    f"{C('NANYA_DALAPAY_MERCHANT_ID')} et {C('NANYA_DALAPAY_SECRET_KEY')}.",
    f"Pour les essais, l'opérateur <b>simulateur</b> : {C('NANYA_DALAPAY_PROVIDER_ID=14')}. En production, "
    f"Lumicash : {C('NANYA_DALAPAY_PROVIDER_ID=2195')}.",
    "Les limites du contrat : le barème public va de 1 000 à 1 000 000 FBu par paiement ; une facture plus élevée "
    "se paie en plusieurs fois.",
])
story.append(P(
    "Rien à configurer pour les avis : l'adresse est envoyée avec chaque paiement et chaque avis est signé avec la "
    "clé secrète (HMAC-SHA512). Le parent reçoit la demande sur son téléphone et la valide avec *163# et son code "
    "Lumicash ; il n'y a pas de page de paiement."))

story += section("6. Essais à faire avant d'ouvrir aux parents")
story.append(P("Avec les clés de test, depuis un compte parent d'un établissement du bon pays :"))
story.append(table([
    ["Essai", "Résultat attendu"],
    ["Payer une petite facture, paiement accepté.", "Reçu créé, facture et couleur à jour, montant correct."],
    ["Payer puis refuser (ou laisser expirer) le paiement.", "Aucun reçu ; la facture reste due."],
    ["Payer une partie seulement du reste dû.", "Reçu partiel ; le reste dû diminue d'autant."],
    ["Fermer la page avant la fin, puis revenir.", "Le paiement est retrouvé et enregistré une seule fois."],
    ["Envoyer deux fois le même avis (outil du fournisseur).", "Un seul reçu."],
    ["Comparer avec le relevé du fournisseur.", "Mêmes montants, même référence."],
], [CONTENT_W / 2, CONTENT_W / 2]))
story.append(P(
    "Puis, avec les clés de production, <b>un vrai paiement de petit montant</b> (1 000 FBu ou 500 FCFA) payé par un "
    "membre du personnel : il doit apparaître sur le compte de reversement de l'école. Ce n'est qu'après cela que "
    "le paiement en ligne est annoncé aux parents."))
story.append(callout(
    "Ne jamais mettre les clés ailleurs que sur le serveur",
    f"Les clés vont uniquement dans le fichier {C('.env')} du serveur (jamais dans le dépôt, un e-mail ou une "
    "conversation). Elles donnent accès à l'argent encaissé : si l'une d'elles circule, régénérez-la dans l'espace "
    "marchand et remplacez-la sur le serveur."))

story += section("7. Points du code à confirmer au premier essai réel")
story.append(P(
    "Les intégrations suivent la documentation publiée par chaque fournisseur. Quelques détails ne peuvent être "
    "confirmés qu'avec un vrai compte ; si un essai échoue, c'est là qu'il faut regarder (journal du serveur : "
    f"{C('docker compose logs app')})."))
story.append(table([
    ["Fournisseur", "À confirmer", "Fichier"],
    ["FedaPay", "Format de l'en-tête de signature des avis et numéros de test Mobile Money au Togo.", "FedaPayProvider.java"],
    ["iHela", "Format des avis ; noms des statuts renvoyés par bill/verify ; jeton OAuth2 en production (VPN).", "IhelaProvider.java"],
    ["Dalapay", "Ordre des champs dans la signature ; noms des statuts (succès, échec, en attente).", "DalapayProvider.java"],
], [70, CONTENT_W - 190, 120]))
story.append(P(f"Les trois fichiers sont dans {C('src/main/java/com/nanya/etablissement/core/payments/')}. "
               "<b>Quand c'est fait</b>, mettez à jour le chapitre 7.2 du guide d'installation (retirer la mention "
               "« jamais testé ») et notez la date du premier vrai paiement de chaque fournisseur."))

if __name__ == "__main__":
    build(OUT, story, TITLE, "Paiement en ligne : ce qu'il reste à faire", f"Nanya Établissement · Paiements à faire · {DATE}")
