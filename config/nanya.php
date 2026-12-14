<?php

/** Settings specific to Nanya Établissement. */
return [
    // Shown on the privacy page: who is responsible for the data, and whom to write to.
    'privacy' => [
        'controller' => env('PRIVACY_CONTROLLER', 'Groupe Scolaire Nanya'),
        'contact' => env('PRIVACY_CONTACT', 'la direction de l’établissement'),
        // Years a former pupil's file is kept before it is anonymised.
        'retention_years' => (int) env('PRIVACY_RETENTION_YEARS', 10),
    ],
];
