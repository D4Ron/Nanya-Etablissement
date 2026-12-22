"""
Builds docs/Nanya-Etablissement-Manuel-utilisateur.pdf, the user manual of Nanya Établissement:
one chapter per space (group administrator, direction, secretariat, teaching, university,
finance, teachers, families), in French, for people who use the application, not the code.

Regenerate it when a screen changes, rather than editing the PDF:

    python docs/build-user-manual-pdf.py
"""

import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from pdfstyle import CONTENT_W, P, Spacer, bullets, build, callout, cover, section, steps, table, tip  # noqa: E402

DATE = "21 décembre 2026"
TITLE = "Nanya Établissement — Manuel d'utilisation"
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "Nanya-Etablissement-Manuel-utilisateur.pdf")

story = cover(TITLE, f"Écoles, préscolaire, primaire, collège, lycée et université · {DATE}")

story.append(P(
    "Ce manuel explique l'application à ceux qui l'utilisent : direction, secrétariat, service académique, "
    "comptabilité et caisse, enseignants, parents, élèves et étudiants. Chaque chapitre correspond à un espace. "
    "Inutile de tout lire : la table du chapitre 1 dit quels chapitres concernent votre rôle."))
story.append(P(
    "Les écrans changent selon le rôle et selon les <b>modules</b> activés pour l'établissement (par exemple, "
    "un établissement sans université ne voit pas le menu Université). Si un menu décrit ici n'apparaît pas, "
    "votre rôle n'y a pas droit ou le module n'est pas activé : demandez à la direction."))

# 1 -------------------------------------------------------------------------------------
story += section("1. Se connecter")
story += steps([
    "Ouvrez l'adresse de l'école dans un navigateur (ordinateur ou téléphone), par exemple "
    "<b>https://ecole.example.tg</b>. La page d'accueil présente l'application : cliquez sur <b>Se connecter</b>.",
    "Tapez votre <b>e-mail ou votre numéro de téléphone</b>, puis votre mot de passe. "
    "Laissez <b>Rester connecté sur cet appareil</b> coché sur votre téléphone ou votre ordinateur ; décochez-le "
    "sur un ordinateur partagé.",
    "À la première connexion, le mot de passe reçu est <b>provisoire</b> : l'application demande d'en choisir "
    "un nouveau (8 caractères au moins) avant d'aller plus loin.",
])
story.append(P(
    "L'application ouvre l'espace qui correspond à votre rôle : le <b>bureau</b> (direction, secrétariat, "
    "service académique, comptabilité, caisse), l'<b>espace enseignant</b> ou l'<b>espace famille</b> "
    "(parents, élèves, étudiants). Une personne qui travaille dans deux établissements du groupe choisit "
    "l'établissement en haut du menu de gauche."))
story.append(P(
    "Une personne peut avoir <b>plusieurs rôles</b> : une enseignante qui est aussi parent d'élève, un comptable "
    "qui tient aussi la caisse, un agent d'accueil qui est aussi parent. Ses droits sont la somme de ses rôles. "
    "Si ses rôles ouvrent plusieurs espaces, le menu de gauche montre <b>Mon espace</b> (Bureau, Espace "
    "enseignant, Espace parent) pour passer de l'un à l'autre ; dans l'espace famille, le dernier onglet ramène "
    "au bureau."))
story.append(callout(
    "Mot de passe oublié",
    "Il n'y a pas d'envoi par e-mail : la personne s'adresse à la direction, qui lui donne un nouveau mot de "
    "passe provisoire depuis Réglages, Comptes et rôles, bouton « Nouveau mot de passe ». Vérifiez l'identité "
    "de la personne avant de le lui remettre."))

story.append(P("Installer l'application", "h3"))
story.append(P(
    "Nanya s'installe comme une application, sur téléphone, tablette ou ordinateur, sans passer par un magasin "
    "d'applications : bouton <b>Installer l'application</b> sur la page de connexion, en bas du menu de gauche ou "
    "dans Mon compte. Avec Chrome ou Edge (Android, Windows, Mac), l'installation se fait en un clic. Sur iPhone et "
    "iPad, le bouton explique comment faire dans Safari : <b>Partager</b>, puis <b>Sur l'écran d'accueil</b>. "
    "L'application installée se met à jour toute seule."))

story.append(P("Sans connexion", "h3"))
story.append(P(
    "La première connexion demande internet. Ensuite, si <b>Rester connecté</b> est coché, l'appareil enregistre "
    "les données de votre espace et l'application s'ouvre sans réseau et sans mot de passe, avec un bandeau "
    "<b>Hors connexion · données du ...</b>. Tant qu'elle est ouverte et connectée, elle se met à jour toute seule "
    "toutes les 15 minutes ; elle ne le fait pas quand elle est fermée. Sans réseau, on peut continuer à "
    "<b>faire l'appel</b>, <b>saisir des notes</b>, <b>remplir le cahier de textes</b>, le livret de compétences, "
    "la présence des enseignants et <b>enregistrer une candidature</b> : ces "
    "enregistrements attendent sur l'appareil (le bandeau en donne le nombre) et partent seuls dès le retour de la "
    "connexion, avec la date du jour où ils ont été faits. Les données sont alors actualisées. Chaque envoi n'est "
    "compté qu'une fois, même s'il part deux fois."))
story += bullets([
    "La connexion reste valable <b>30 jours</b> et se prolonge chaque jour où l'application est utilisée avec "
    "internet. Après 30 jours sans internet, il faut se reconnecter en ligne.",
    "<b>Mon compte</b>, cadre <b>Hors connexion</b> : date de la dernière mise à jour, enregistrements en attente "
    "et bouton <b>Mettre à jour maintenant</b>.",
    "Téléphone perdu ou volé : <b>changez votre mot de passe</b> (ou demandez au secrétariat de le réinitialiser). "
    "Cela déconnecte tous les autres appareils dès qu'ils retrouvent internet.",
    "Les paiements, les inscriptions définitives, les comptes et le contrôle des badges demandent la connexion : ils ont "
    "besoin de la réponse du serveur tout de suite.",
    "Si le serveur refuse un enregistrement fait hors connexion (par exemple une note au-dessus du barème), le "
    "bandeau le signale : <b>Voir</b> montre lequel, pour le refaire.",
    "Les données gardées sur l'appareil sont effacées à la déconnexion. Les enregistrements pas encore envoyés "
    "sont gardés et partent à la prochaine connexion du même compte.",
    "Si la base de données principale de l'école tombe en panne, une base de secours prend le relais : les écrans "
    "restent consultables, et l'appel, les notes et le cahier de textes attendent comme hors connexion. Les "
    "personnes déjà connectées continuent ; une nouvelle connexion attend que le technicien ait rétabli la base.",
])

story.append(P("Qui voit quoi", "h3"))
story.append(table([
    ["Rôle", "Espace et menus principaux", "Chapitres"],
    ["Super administrateur", "Tous les établissements, leurs modules, les administrateurs, tous les menus", "2, puis tous"],
    ["Administrateur", "Ses domaines (finances, scolarité...) dans le seul établissement où il est rattaché", "2.3, puis ses domaines"],
    ["Direction", "Tout l'établissement, dont réglages, comptes, frais, échéances, badges, journal", "3 à 8, 11"],
    ["Service académique, chef de département", "Pédagogie, structure, élèves, université (jurys)", "4, 5, 6"],
    ["Secrétariat, affaires estudiantines", "Élèves, admissions, import, présences, factures, badges", "4, 5, 11"],
    ["Comptabilité", "Frais, échéances, caisse, bordereaux, relevés bancaires, impayés, rapport du jour", "8"],
    ["Accueil et contrôle d'accès", "Contrôle d'accès seulement : scanner les badges à l'entrée", "11.3"],
    ["Caisse", "Caisse, bordereaux, consultation des élèves", "8"],
    ["Chargé du personnel", "Personnel, présence des enseignants", "3.4, 6.6"],
    ["Conseil d'administration, assurance qualité", "Consultation : tableau de bord, résultats, finances, journal", "3, 6, 8"],
    ["Enseignant", "Espace enseignant : journée, appel, notes, cahier de textes", "9"],
    ["Parent, élève, étudiant", "Espace famille : notes, absences, devoirs, emploi du temps, paiements", "10"],
], [150, 250, CONTENT_W - 400]))

# 2 -------------------------------------------------------------------------------------
story += section("2. Super administrateur et administrateurs")
story.append(P(
    "Le compte créé à l'installation est celui du <b>super administrateur</b>. Il n'est "
    "<b>rattaché à aucun établissement</b> : il les voit tous, présents et futurs, avec tous les droits dans chacun. "
    "À la connexion, il arrive sur la <b>Vue du groupe</b>. Pour travailler dans un établissement, il clique sur "
    "<b>Ouvrir</b> ou le choisit en haut du menu ; <b>Tous les établissements</b> le ramène au groupe."))
story.append(P("2.1 Créer un établissement", "h3"))
story += steps([
    "Pilotage, Établissements et modules, bouton <b>Nouvel établissement</b>.",
    "Nom, adresse courte (lettres minuscules, chiffres, tirets : elle sert dans le lien de pré-inscription), "
    "type (école ou université), pays (fixe la monnaie et l'indicatif téléphonique), préfixe des matricules.",
    "Tous les modules sont activés au départ, sauf Badges ; désactivez ceux dont l'établissement n'a pas besoin.",
    "Changez d'établissement en haut du menu, puis Réglages, Comptes et rôles : donnez l'accès <b>Direction</b> "
    "au directeur. L'application affiche son mot de passe provisoire une seule fois : remettez-le en main propre.",
])
story.append(P("2.2 Modules", "h3"))
story.append(table([
    ["Module", "Ce qu'il apporte"],
    ["Administration et apprenants", "Années, cycles, niveaux, classes, salles, sites, élèves, parents, personnel, admissions. Toujours actif."],
    ["Pédagogie", "Matières et programmes, emplois du temps, appel, cahier de textes, notes, bulletins, délibérations."],
    ["Finances", "Frais, factures, caisse et reçus, bordereaux et relevés bancaires, impayés, paiement en ligne."],
    ["Université (LMD)", "Facultés, filières, unités d'enseignement, crédits, jurys de semestre, relevés de notes."],
    ["Préscolaire", "Livret de compétences (acquis, en cours, non acquis) au lieu des notes."],
    ["Badges et contrôle d'accès", "Cartes d'élève à QR code, contrôle à l'entrée, scanners fixes (chapitre 11). "
     "Désactivé à la création d'un établissement : l'activer quand l'école a ses cartes et ses lecteurs."],
], [140, CONTENT_W - 140]))
story.append(P(
    "Un module désactivé disparaît des écrans et le serveur refuse ses demandes. <b>Ses données sont gardées</b> : "
    "le réactiver les fait réapparaître. Un module qui en demande un autre (Université demande Pédagogie) "
    "est désactivé avec lui."))

story.append(P("2.3 Super administrateurs et administrateurs", "h3"))
story.append(P(
    "Pilotage, <b>Administrateurs</b> (super administrateurs seulement). Deux niveaux au-dessus des rôles de "
    "l'établissement :"))
story += bullets([
    "<b>Super administrateur</b> : tous les droits dans tous les établissements, sans rattachement. Lui seul crée les établissements, "
    "active les modules, nomme ou retire les administrateurs et les autres super administrateurs. À réserver à une "
    "ou deux personnes ; il en reste toujours au moins un, et personne ne peut se retirer ses propres droits.",
    "<b>Administrateur</b> : une personne <b>rattachée à un seul établissement</b> et chargée de certains "
    "<b>domaines</b> (par exemple ses finances, ou sa scolarité), sans rôle dans cet établissement. Il ne voit pas "
    "les autres. Pour le changer d'établissement : bouton Modifier.",
])
story.append(table([
    ["Domaine", "Ce que l'administrateur peut faire"],
    ["Administration", "Établissement, années et classes, salles, personnel, comptes et rôles"],
    ["Scolarité", "Élèves, admissions, import, présences, données personnelles"],
    ["Pédagogie", "Programmes, emplois du temps, notes, résultats, bulletins, université"],
    ["Finances", "Frais, échéances, caisse, bordereaux, relevés bancaires, rapports"],
    ["Badges et entrées", "Badges, scanners, contrôle et journal des entrées"],
    ["Supervision", "Tout consulter sans rien modifier, et le journal des actions"],
], [120, CONTENT_W - 120]))
story.append(callout(
    "Un administrateur ne peut pas sortir de son périmètre",
    "Il ne peut pas se donner un rôle à lui-même, ni donner un rôle qui ouvre plus de droits que les siens (un "
    "administrateur de la scolarité ne peut pas nommer un comptable), ni changer le rôle ou le mot de passe d'un "
    "autre compte d'administration. Le mot de passe d'un administrateur se change dans l'écran Administrateurs. "
    "Chaque nomination, modification ou retrait est inscrit au journal."))
story.append(P("2.4 Vue du groupe", "h3"))
story.append(P(
    "<b>Vue du groupe</b> (super administrateurs seulement) : tous les établissements côte à côte, "
    "élèves actifs, classes, personnel, absents du jour, admissions à traiter, encaissé du jour, reste à encaisser "
    "et élèves en retard de paiement. <b>Ouvrir</b> passe dans l'établissement."))

# 3 -------------------------------------------------------------------------------------
story += section("3. Direction : préparer la rentrée")
story.append(P("Dans cet ordre, car chaque étape sert à la suivante.", "body"))
story.append(P("3.1 L'établissement", "h3"))
story.append(P(
    "Réglages, <b>Établissement</b> : nom, adresse, téléphone, e-mail. Ces informations sont imprimées sur les "
    "bulletins, les reçus et les relevés. Réglages, <b>Modèle de bulletin</b> : moyenne pondérée par "
    "coefficients ou moyenne simple, ligne du ministère en en-tête, devise, seuil de passage, rang affiché ou non."))
story.append(P("3.2 Années, cycles, niveaux, sites, salles, classes", "h3"))
story.append(P("Réglages, <b>Années, classes, salles</b> :"))
story += bullets([
    "<b>Année scolaire</b> : nom, dates, découpage en trimestres ou semestres (les périodes sont créées toutes "
    "seules). Une seule année est « en cours » : c'est celle que tous les écrans utilisent.",
    "<b>Cycles</b> (préscolaire, primaire, collège, lycée, université...) puis leurs <b>niveaux</b> (CP1, 6e, "
    "Licence 1...). Cochez « dernier niveau du cycle » pour la classe de fin d'études.",
    "<b>Sites</b> (campus) et <b>salles</b>, avec leur capacité.",
    "<b>Classes</b> de l'année : niveau, site, salle habituelle, effectif maximum, filière pour l'université.",
])
story.append(P("3.3 Matières et programmes", "h3"))
story.append(P(
    "Pédagogie, <b>Matières et programmes</b> : créez les matières, puis pour chaque niveau le programme "
    "(coefficient, crédits, heures par semaine). Dans la même page, pour chaque classe, choisissez "
    "l'<b>enseignant de chaque matière</b> : c'est ce qui donne à l'enseignant ses classes, son appel et ses notes."))
story.append(P("3.4 Personnel et comptes", "h3"))
story += bullets([
    "Personnes, <b>Personnel</b> : enseignants, surveillants, éducateurs, agents, avec contrat et qualification. "
    "Créer un membre du personnel crée son compte et affiche un mot de passe provisoire, <b>une seule fois</b>.",
    "Réglages, <b>Comptes et rôles</b> : une ligne par personne, avec ses rôles. <b>Donner un accès</b> : "
    "cochez un ou plusieurs rôles (secrétariat, comptabilité, caisse, accueil...). Si la personne a déjà un "
    "compte (même e-mail ou téléphone), les rôles s'y ajoutent et son mot de passe ne change pas. "
    "<b>Ajouter un rôle</b> sur sa ligne pour en donner un de plus ; la croix sur un rôle le retire.",
    "Quand quelqu'un quitte l'école : retirer tous ses rôles le jour même. Son compte et l'historique restent.",
])
story.append(P("3.5 Frais", "h3"))
story.append(P("Finances, <b>Frais et facturation</b> : voir le chapitre 8."))
story.append(P("3.6 En cours d'année", "h3"))
story += bullets([
    "<b>Vue d'ensemble</b> : élèves actifs, absents du jour, admissions à traiter, encaissé du jour, reste à "
    "encaisser, bordereaux à vérifier, SMS envoyés.",
    "Réglages, <b>Annonces</b> : un message à tout l'établissement ou à certains rôles (parents, enseignants...). "
    "Il arrive dans la cloche de chaque destinataire.",
    "Réglages, <b>Journal des actions</b> : qui a créé, modifié ou supprimé quoi, et quand.",
])
story.append(callout(
    "Sécurité",
    "Ne prêtez jamais un compte : chaque action est enregistrée au nom de la personne connectée. Un mot de passe "
    "provisoire se remet en main propre, jamais par WhatsApp ou par un groupe."))

# 4 -------------------------------------------------------------------------------------
story += section("4. Secrétariat : élèves et familles")
story.append(P("4.1 Inscrire les élèves en début d'année (fichier Excel)", "h3"))
story += steps([
    "Scolarité, <b>Importer des élèves</b>. Une ligne par élève avec les colonnes : nom, prénom, sexe, date de "
    "naissance, classe, matricule (facultatif), parent, téléphone parent.",
    "Le nom de la classe doit être exactement celui de l'application pour l'année en cours.",
    "Laissez cochée « Vérifier seulement » et envoyez : rien n'est enregistré, l'application liste les erreurs.",
    "Corrigez le fichier jusqu'à zéro erreur, décochez « Vérifier seulement » et renvoyez. "
    "S'il reste une seule erreur, rien n'est enregistré : on ne se retrouve jamais avec la moitié d'une liste.",
])
story.append(P("4.2 Inscrire un élève en cours d'année", "h3"))
story.append(P(
    "Scolarité, Élèves, <b>Inscrire un élève</b> : identité, classe, type (nouvelle inscription, réinscription, "
    "transfert) et un parent. Le matricule est donné automatiquement si vous le laissez vide. "
    "Sur la fiche de l'élève : ajouter des parents, les <b>personnes autorisées à venir chercher l'enfant</b> "
    "(avec leur pièce d'identité), changer de classe, enregistrer un départ."))
story.append(callout(
    "Le téléphone du parent est sa clé",
    "Le parent crée son accès avec le numéro donné à l'inscription, et les SMS (absences, notes, reçus) partent "
    "vers ce numéro. Vérifiez-le à chaque inscription."))
story.append(P("4.3 Admissions et pré-inscription en ligne", "h3"))
story += bullets([
    "Scolarité, <b>Admissions</b> : les candidatures reçues au guichet ou en ligne. La page affiche le "
    "<b>lien de pré-inscription</b> de l'établissement, à publier sur le site ou les réseaux de l'école.",
    "Bouton <b>Traiter</b> : décision (en examen, test prévu avec sa date et sa note, acceptée, liste d'attente, "
    "refusée). Une candidature acceptée s'inscrit dans une classe en un clic ; l'élève est créé avec son parent.",
    "Le candidat suit son dossier sur la page publique « Suivre un dossier » avec sa référence et le téléphone "
    "ou l'e-mail du parent. Il y voit l'état, la date du test et les pièces encore attendues.",
])
story.append(P("4.4 Accès des familles", "h3"))
story.append(P(
    "Les parents créent eux-mêmes leur accès (chapitre 10). Un parent sans téléphone qui reçoit les SMS : "
    "Réglages, Comptes et rôles, Donner un accès, rôle Parent ; remettez-lui le mot de passe provisoire."))
story.append(P("4.5 Données personnelles", "h3"))
story += bullets([
    "Fiche de l'élève, <b>Exporter ses données</b> : un fichier avec tout ce que l'école détient sur l'élève, "
    "à remettre à la famille qui le demande.",
    "<b>Anonymiser</b> (direction) : nom, contacts et santé sont effacés ; les notes et paiements restent pour "
    "les statistiques, sans le nom. C'est définitif.",
])

# 5 -------------------------------------------------------------------------------------
story += section("5. Présences")
story.append(P(
    "Pédagogie, <b>Présences</b> : choisissez la classe et le jour. Tous les élèves sont présents par défaut ; "
    "marquez seulement les absents et les retards (avec les minutes), puis <b>Enregistrer l'appel</b>. "
    "Les familles des absents reçoivent un SMS. Refaire l'appel du même jour corrige le précédent."))
story.append(P(
    "Une absence se <b>justifie</b> depuis la même page (bouton Justifier, avec le motif). La famille voit "
    "l'absence et sa justification dans son espace."))

# 6 -------------------------------------------------------------------------------------
story += section("6. Pédagogie : emplois du temps, notes, bulletins")
story.append(P("6.1 Emplois du temps", "h3"))
story.append(P(
    "Pédagogie, <b>Emplois du temps</b>, choisir la classe, <b>Ajouter un cours</b> : matière (et donc "
    "enseignant), jour, heures, salle. L'application refuse un cours qui chevauche un autre cours de la classe, "
    "de l'enseignant ou de la salle."))
story.append(P("6.2 Notes", "h3"))
story += steps([
    "Pédagogie, <b>Notes</b>, classe et période, <b>Nouvelle évaluation</b> : matière, titre, type "
    "(interrogation, devoir, composition...), date, noté sur combien, poids.",
    "Saisir les notes de chaque élève, cocher « Absent » si besoin, ajouter une appréciation.",
    "Les familles ne voient rien tant que l'évaluation n'est pas <b>publiée</b>. La direction et le service "
    "académique publient (bouton <b>Publier aux familles</b>) : chaque famille reçoit un SMS avec la note, la "
    "moyenne, la note la plus basse et la plus haute de la classe.",
])
story.append(P("6.3 Résultats et bulletins", "h3"))
story.append(P(
    "Pédagogie, <b>Résultats et bulletins</b> : moyennes par matière et générale, rang, moyenne de la classe, "
    "nombre d'élèves au-dessus du seuil. Seules les évaluations publiées comptent. Bouton <b>Bulletin</b> sur "
    "chaque ligne (ou sur la fiche de l'élève) : le PDF à imprimer."))
story.append(P(
    "<b>Rapport de fin d'année</b> (bouton en haut de la même page) : le rapport de compositions demandé par "
    "l'inspection. Choisissez le cycle (collège, lycée...), la période (l'année entière ou un trimestre) et si "
    "seules les compositions comptent. Il s'affiche, puis <b>Télécharger (Excel)</b> donne le classeur au format du "
    "modèle, avec ses deux feuilles :"))
story += bullets([
    "<b>RAPPORT</b> : pour chaque niveau puis au total, garçons, filles et total des inscrits, absents, abandons, "
    "élèves qui ont composé, admis et échoués, et leurs pourcentages.",
    "<b>FOURCHETTE</b> : pour chaque niveau et matière, la note la plus basse, la plus haute, la moyenne, et le "
    "nombre d'élèves entre 0 et 6, 6 et 10, 10 et 15, 15 et 20.",
])
story.append(P(
    "Les règles : un abandon est un élève sorti de l'établissement ; a composé l'élève qui a au moins une note sur "
    "la période (même non publiée) ; est admis celui dont la moyenne atteint le seuil de passage, ou, pour l'année "
    "entière, celui que la délibération a admis. Absents = inscrits − abandons − ont composé. Un élève sans sexe "
    "renseigné n'est pas compté : l'écran le signale. Les cases vertes du classeur peuvent être corrigées à la "
    "main, les totaux et pourcentages suivent. Un super administrateur peut sortir le rapport de tous les "
    "établissements du groupe, une ligne chacun ; un administrateur, celui de son établissement."))
story.append(P("6.4 Délibérations de fin d'année", "h3"))
story.append(P(
    "Pédagogie, <b>Délibérations</b> : la moyenne annuelle et une décision proposée (admis, redouble...) "
    "d'après le seuil de passage. Le conseil peut changer chaque décision, puis <b>Enregistrer les décisions</b>."))
story.append(P("6.5 Préscolaire", "h3"))
story.append(P(
    "Préscolaire, <b>Livret de compétences</b> : pour chaque enfant et chaque période, les compétences par "
    "domaine (langage, motricité, vivre ensemble, découverte du monde, arts), acquises, en cours ou non acquises."))
story.append(P("6.6 Présence des enseignants", "h3"))
story.append(P(
    "Pédagogie, <b>Présence des enseignants</b> : <b>Pointer un cours</b> du jour (présent, en retard, absent). "
    "Le tableau donne, sur une période, les cours pointés, les absences et les heures assurées : la base de la "
    "paie des vacataires."))

# 7 -------------------------------------------------------------------------------------
story += section("7. Université (LMD)")
story += bullets([
    "Université, <b>Facultés, filières, UE</b> : facultés et instituts (affiliés ou non), départements, "
    "filières (licence, master, doctorat, professionnelle), puis pour chaque niveau et semestre les "
    "<b>unités d'enseignement</b> avec leurs crédits et la note éliminatoire.",
    "Rattachez chaque matière à son UE dans Matières et programmes (programme du niveau).",
    "Université, <b>Jurys de semestre</b> : moyenne de chaque UE ; une UE est acquise à 10/20, ou compensée par "
    "la moyenne du semestre si aucune note n'est éliminatoire. <b>Clore le semestre</b> enregistre les résultats.",
    "Bouton <b>Relevé</b> : le relevé de notes PDF de l'étudiant, avec tous les semestres clos.",
])

# 8 -------------------------------------------------------------------------------------
story += section("8. Finances")
story.append(P("8.1 Frais et facturation", "h3"))
story.append(P(
    "Finances, <b>Frais et facturation</b> : la grille des frais de l'année (scolarité en tranches, inscription, "
    "tenue...), avec le niveau concerné, le montant, l'échéance et la référence de la décision. Puis "
    "<b>Facturer une classe</b> : chaque élève reçoit une facture d'après la grille. Une facture par élève et par "
    "année : refaire l'opération ajoute seulement ce qui manque (nouveaux élèves, frais ajoutés à la grille)."))
story.append(P("8.2 Caisse", "h3"))
story += steps([
    "Finances, <b>Caisse</b> : cherchez l'élève (nom ou matricule) et ouvrez sa fiche.",
    "Sur la facture, <b>Encaisser</b> : montant, mode (espèces, Mobile Money, virement, chèque...), référence "
    "de la transaction s'il y en a une, nom du payeur.",
    "Le reçu numéroté s'ouvre en PDF pour l'impression. Le montant ne peut pas dépasser le reste à payer.",
])
story.append(P("8.3 Bordereaux et relevés bancaires", "h3"))
story += bullets([
    "Quand une famille paie à la banque : Finances, <b>Bordereaux bancaires</b>, Saisir un bordereau "
    "(matricule de l'élève, banque, référence, montant, date). Ce n'est qu'une déclaration.",
    "Comptabilité : Finances, <b>Relevés bancaires</b>, importer le relevé de la banque (CSV ou Excel avec les "
    "colonnes date, référence, montant). Un bordereau retrouvé sur le relevé (même banque, référence et "
    "montant) devient un paiement avec son reçu. Les lignes restantes s'affectent à la main à un élève.",
])
story.append(P("8.4 Suivi", "h3"))
story += bullets([
    "Finances, <b>Impayés</b> : les élèves en retard de paiement, le montant échu et le téléphone de la famille.",
    "Finances, <b>Rapport du jour</b> : encaissé du jour par mode de paiement, reçus, bordereaux en attente, "
    "facturé, encaissé et reste à encaisser sur l'année. Bouton Imprimer pour la clôture de caisse.",
])
story.append(P("8.5 Paiement en ligne des parents", "h3"))
story.append(P(
    "Quand il est activé, le parent paie depuis son espace : au Togo par Mobile Money (FedaPay), au Burundi par "
    "son compte iHela ou sa banque partenaire, ou par Lumicash (Dalapay), selon ce que l'école a choisi. Le paiement "
    "apparaît tout seul sur la facture, avec son reçu, <b>seulement quand le fournisseur l'a confirmé</b>. Rien à "
    "saisir à la caisse. Sans fournisseur activé, le bouton n'apparaît pas et les parents paient à la caisse ou à la "
    "banque."))

story.append(P("8.6 Échéances : vert, jaune, rouge", "h3"))
story.append(P(
    "Finances, <b>Échéances</b> donne à chaque élève facturé une couleur, calculée chaque jour d'après les dates "
    "d'échéance de la grille des frais. Les paiements soldent d'abord les échéances les plus anciennes."))
story.append(table([
    ["Couleur", "Signification", "À l'entrée (badges)"],
    ["Vert, à jour", "Aucune échéance passée ni proche", "Autorisé"],
    ["Jaune, échéance proche", "Une échéance tombe dans les N jours (7 par défaut)", "Autorisé"],
    ["Rouge, en retard", "Une échéance est passée, après le délai de grâce", "Refusé si le blocage est activé"],
], [120, 230, CONTENT_W - 350]))
story += bullets([
    "<b>Règles</b> (direction et comptabilité), en bas de la page : nombre de jours du jaune, délai de grâce après "
    "l'échéance, et <b>Refuser l'entrée aux élèves en rouge</b>. Ce blocage est désactivé au départ : c'est une "
    "décision de la direction, à annoncer aux familles avant de l'activer.",
    "<b>Dérogation</b> : sur un élève en rouge, accorder l'entrée jusqu'à une date (6 mois au plus) avec un motif, "
    "par exemple un échéancier convenu avec la famille. Elle se termine seule, ou plus tôt avec <b>Mettre fin</b>.",
    "<b>Relancer les familles</b> : choisir les couleurs (rouge, jaune), l'application compte d'abord les SMS, "
    "puis les envoie après confirmation.",
    "La couleur apparaît aussi dans la liste des élèves (colonne Frais), sur la fiche de l'élève et, pour la famille, "
    "dans son espace.",
])

# 9 -------------------------------------------------------------------------------------
story += section("9. Enseignants")
story.append(P("L'espace enseignant fonctionne sur téléphone. Menus : Ma journée, Mes classes, Emploi du temps, Annonces."))
story += bullets([
    "<b>Ma journée</b> : vos cours du jour, avec le bouton <b>Faire l'appel</b> pour chacun.",
    "<b>Appel</b> : tout le monde est présent par défaut, marquez seulement les absents et les retards. Les "
    "familles des absents reçoivent un SMS.",
    "<b>Mes classes</b> : pour chaque classe et matière, l'appel, les notes et le <b>cahier de textes</b> "
    "(ce qui a été fait, et le devoir pour une date : élèves et parents le voient dans leur espace).",
    "<b>Notes</b> : Nouvelle évaluation, puis saisie des notes. Elles restent invisibles des familles jusqu'à "
    "leur publication par la direction ou le service académique.",
    "<b>Annonces</b> : un message aux élèves ou aux parents de l'établissement.",
])
story.append(P(
    "Une classe manque ? C'est le service académique qui attribue les matières aux enseignants (chapitre 3.3)."))

# 10 ------------------------------------------------------------------------------------
story += section("10. Parents, élèves et étudiants")
story.append(P("10.1 Créer mon accès (une seule fois)", "h3"))
story += steps([
    "Sur la page de connexion, lien <b>Parent : créer mon accès</b>.",
    "Choisissez le pays et tapez <b>le numéro de téléphone donné à l'école</b> à l'inscription.",
    "Un <b>code par SMS</b> arrive (valable 15 minutes). Tapez-le, votre nom et le mot de passe choisi.",
])
story.append(P(
    "Rien reçu ? Le numéro enregistré à l'école est sans doute un autre : passez au secrétariat. L'école ne vous "
    "demandera <b>jamais</b> ce code ni votre mot de passe."))
story.append(P("10.2 Ce que je vois", "h3"))
story += bullets([
    "<b>Accueil</b> : dernières notes, reste à payer avec la couleur des échéances (à jour, échéance proche, "
    "en retard), devoirs à faire, absences récentes. Un parent qui a "
    "plusieurs enfants choisit l'enfant en haut de la page.",
    "<b>Notes</b> : les notes publiées par période, et les <b>bulletins</b> en PDF.",
    "<b>Emploi du temps</b>, <b>Devoirs</b>, <b>Absences</b> (justifiées ou non).",
    "<b>Paiements</b> : chaque facture, ce qui est payé et ce qui reste. Bouton <b>Payer par Mobile Money</b> "
    "quand l'école l'a activé : choisissez le montant et le numéro qui paie, puis validez. Au Togo, sur la page "
    "de l'opérateur ; au Burundi, sur la page ou dans l'application iHela (numéro de téléphone de votre compte iHela), "
    "ou, avec Lumicash, en répondant au SMS reçu (*163#, puis votre code). Le reçu apparaît dès que le fournisseur "
    "a confirmé.",
    "La <b>cloche</b> en haut : les annonces de l'école et les avis (paiement reçu...).",
])
story.append(P(
    "Un parent voit tous ses enfants inscrits, et seulement eux. Pour corriger une information ou obtenir une "
    "copie des données de votre enfant, adressez-vous à la direction."))

# 11 ------------------------------------------------------------------------------------
story += section("11. Badges et contrôle d'accès")
story.append(P(
    "Module optionnel. Chaque élève reçoit une carte avec un <b>QR code</b>. À l'entrée, on la passe devant un "
    "lecteur : l'écran dit en une seconde si l'élève peut entrer. Le QR code contient un code au hasard, jamais "
    "le matricule ni le nom : on ne peut pas fabriquer une carte à partir d'informations connues."))
story.append(P("11.1 Préparer les cartes (direction, secrétariat)", "h3"))
story += steps([
    "Entrées, <b>Badges et scanners</b> : choisir la classe.",
    "<b>Délivrer les badges manquants</b> : chaque élève inscrit cette année reçoit un code.",
    "<b>Imprimer les cartes</b> : un PDF au format carte bancaire (85,6 × 54 mm), dix par page A4, à découper ou à "
    "envoyer à un imprimeur de cartes PVC.",
])
story += bullets([
    "<b>Carte perdue</b> : <b>Remplacer</b>. L'ancien code est désactivé et un nouveau est imprimé. Si l'ancienne "
    "carte est présentée, l'écran affiche « Badge désactivé ».",
    "<b>Désactiver</b> sans remplacer : élève exclu, carte volée.",
    "La fiche de chaque élève montre son badge et ses boutons.",
])
story.append(P("11.2 Lecteurs", "h3"))
story += bullets([
    "<b>Lecteur USB ou Bluetooth</b> (douchette 2D) branché sur l'ordinateur ou la tablette de l'accueil : rien "
    "à configurer, il tape le code dans la page Contrôle d'accès comme un clavier. C'est la solution la plus simple.",
    "<b>Caméra</b> du téléphone ou de la tablette : bouton <b>Utiliser la caméra</b> sur la même page (Chrome ou "
    "Edge, sur Android ou ordinateur).",
    "<b>Lecteur fixe ou portique</b> (lecteur à vision, tourniquet) : Badges et scanners, <b>Ajouter un scanner</b>. "
    "L'application affiche une <b>clé</b> une seule fois : la donner à l'installateur, avec la fiche technique "
    "affichée sur la même page. Supprimer le scanner coupe sa clé immédiatement.",
])
story.append(P("11.3 À l'entrée (rôle Accueil et contrôle d'accès)", "h3"))
story.append(P(
    "Le rôle <b>Accueil et contrôle d'accès</b> ne voit que la page Entrées, <b>Contrôle d'accès</b>. Passez la "
    "carte : le résultat s'affiche en grand, avec un bip."))
story.append(table([
    ["Écran", "Que faire"],
    ["Vert, Accès autorisé", "Laisser entrer."],
    ["Jaune, Accès autorisé", "Laisser entrer ; une échéance approche (rien à dire à l'élève)."],
    ["Rouge, Accès autorisé", "Laisser entrer ; l'écran rappelle d'orienter la famille vers la comptabilité."],
    ["Rouge, Accès refusé", "Paiement en retard et blocage activé : orienter l'élève ou le parent vers la comptabilité."],
    ["Badge inconnu, désactivé, élève suspendu ou non inscrit", "Ne pas laisser entrer ; appeler le secrétariat."],
], [190, CONTENT_W - 190]))
story.append(P(
    "L'écran ne montre <b>jamais de montant</b> : la personne à l'entrée sait qu'il y a un retard, pas combien. "
    "Chaque passage est enregistré (Badges et scanners, <b>Derniers passages</b>)."))

# 12 ------------------------------------------------------------------------------------
story += section("12. Questions fréquentes")
story.append(table([
    ["Situation", "Que faire"],
    ["Un menu décrit ici n'apparaît pas", "Votre rôle n'y a pas droit, ou le module n'est pas activé. Voir la direction."],
    ["Mot de passe oublié", "La direction donne un nouveau mot de passe provisoire (Comptes et rôles)."],
    ["Un parent ne reçoit pas le code SMS", "Vérifier le numéro sur la fiche de l'élève, puis recommencer la création d'accès."],
    ["Les familles ne voient pas les notes", "L'évaluation n'est pas publiée : Notes, ouvrir l'évaluation, Publier aux familles."],
    ["Bulletin vide ou incomplet", "Seules les évaluations publiées de la période comptent."],
    ["« Classe inconnue » à l'import", "Le nom de la classe du fichier doit être celui de l'application, pour l'année en cours."],
    ["Un cours est refusé dans l'emploi du temps", "Il chevauche un autre cours de la classe, de l'enseignant ou de la salle."],
    ["Un élève en rouge a payé mais reste refusé", "Le paiement doit être enregistré (caisse, bordereau rapproché ou paiement en ligne confirmé). En attendant, une dérogation de quelques jours."],
    ["Une carte ne passe pas au lecteur", "Taper le code imprimé sous le QR code dans le champ, ou remplacer la carte si elle est abîmée."],
    ["Un paiement a été saisi par erreur", "Un reçu ne s'annule pas dans l'application (il reste dans l'historique). Prévenir la direction et la comptabilité, qui régularisent."],
], [190, CONTENT_W - 190]))
story.append(Spacer(1, 6))
story.append(tip(
    "Démonstration",
    "Une démonstration avec des données fictives est en ligne sur https://nanya-etablissement.vercel.app : utile "
    "pour former le personnel sans toucher aux vraies données."))
story.append(Spacer(1, 6))
story.append(P(
    "Manuel généré par docs/build-user-manual-pdf.py : le modifier et le relancer quand un écran change, "
    "plutôt que de corriger le PDF à la main.", "foot"))

if __name__ == "__main__":
    build(OUT, story, TITLE, "Manuel d'utilisation de Nanya Établissement", f"{TITLE} · {DATE}")
