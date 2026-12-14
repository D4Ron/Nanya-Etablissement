<x-layouts.public title="Confidentialité — Nanya" :wide="true">
    @php($p = config('nanya.privacy'))
    <h1>Vos données personnelles</h1>
    <p class="muted">Ce que l’école enregistre sur les élèves et leurs familles, pourquoi, et vos droits.</p>

    <h2>Qui est responsable</h2>
    <p>{{ $p['controller'] }}. Pour toute question ou demande : {{ $p['contact'] }}.</p>

    <h2>Ce qui est enregistré</h2>
    <ul>
        <li>L’identité de l’élève (nom, date et lieu de naissance, sexe), sa classe et son parcours.</li>
        <li>Les responsables : nom, lien avec l’enfant, téléphone, e-mail facultatif.</li>
        <li>Les personnes autorisées à venir chercher l’enfant et la pièce d’identité présentée.</li>
        <li>La vie scolaire : présences, notes, bulletins, cahier de texte.</li>
        <li>Les frais de scolarité et les paiements, avec leurs reçus.</li>
        <li>Les SMS envoyés à la famille (absences, notes, paiements).</li>
        <li>Les informations de santé que la famille choisit de donner (allergies, traitements), visibles par l’administration seulement.</li>
    </ul>

    <h2>Pourquoi</h2>
    <p>Pour scolariser l’élève : l’inscrire, l’évaluer, prévenir la famille, encaisser les frais et délivrer les documents officiels. Rien n’est vendu ni utilisé à des fins publicitaires.</p>

    <h2>Qui y a accès</h2>
    <p>Chaque membre du personnel ne voit que ce que son rôle exige, et seulement dans son établissement : un enseignant voit ses classes, la caisse voit les paiements. Un parent ne voit que ses propres enfants. Chaque modification est tracée (qui, quoi, quand).</p>
    <p>Les SMS passent par un opérateur de messagerie, et les paiements en ligne par un prestataire de paiement : ils ne reçoivent que ce qui est nécessaire (numéro, message, montant).</p>

    <h2>Combien de temps</h2>
    <p>Le dossier est conservé pendant la scolarité, puis {{ $p['retention_years'] }} ans après le départ de l’élève pour pouvoir délivrer des attestations. Il est ensuite anonymisé : les notes et paiements restent, sans le nom.</p>

    <h2>Vos droits</h2>
    <p>Vous pouvez obtenir une copie de toutes les données de votre enfant, faire corriger une information inexacte, et, une fois l’élève parti, demander l’anonymisation de son dossier. Adressez-vous à {{ $p['contact'] }}.</p>
    <p class="muted">Ces règles suivent les lois sur la protection des données personnelles du Togo (loi n° 2019-014) et du Burundi. Ce texte est à faire valider par le responsable juridique de l’établissement.</p>
</x-layouts.public>
