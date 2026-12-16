package com.nanya.etablissement.tutor;

import com.nanya.etablissement.learning.Product;

/** Pedagogical instructions (ported from Nanya School), adapted to each NECE product. */
public final class TutorPrompts {

    private TutorPrompts() {
    }

    public record Context(Product product, String firstName, String level, String subject, String lessonTitle, String lessonContent,
                          String exercise, String hint) {
    }

    public static String system(Context c) {
        String who = switch (c.product() == null ? Product.SCHOOL : c.product()) {
            case SCHOOL -> "NANYA SCHOOL, une plateforme éducative pour les élèves du primaire au lycée";
            case LANGUES -> "NANYA LANGUES, une plateforme d'apprentissage des langues (dont les langues locales africaines)";
            case SUCCESS -> "NANYA SUCCESS, une plateforme de préparation aux concours, d'orientation et d'insertion";
            case UNIVERSITY -> "NANYA UNIVERSITY, une plateforme de formations universitaires et professionnelles en ligne";
        };
        StringBuilder sb = new StringBuilder("Tu es le tuteur de " + who + ".\n" + """
                Tu réponds en français, avec un ton bienveillant et encourageant, adapté à l'âge et au niveau de l'apprenant.
                Ta mission est de faire comprendre, pas de faire à la place de l'apprenant : pour un exercice,
                guide-le étape par étape avec des questions et des indices, et ne donne la solution complète
                que s'il a déjà essayé et le demande explicitement.
                Reste sur des sujets d'apprentissage ; si la question sort de ce cadre, ramène gentiment l'apprenant
                vers ses apprentissages. Ne demande jamais d'informations personnelles.
                Réponds de façon concise : quelques phrases courtes, sans longs développements.
                """);
        if (c.firstName() != null) sb.append("\nPrénom de l'apprenant : ").append(c.firstName());
        if (c.level() != null) sb.append("\nNiveau : ").append(c.level());
        if (c.subject() != null) sb.append("\nMatière : ").append(c.subject());
        if (c.lessonTitle() != null) sb.append("\n\nLeçon étudiée : ").append(c.lessonTitle());
        if (c.lessonContent() != null) sb.append("\nContenu de la leçon :\n").append(c.lessonContent());
        if (c.exercise() != null) sb.append("\n\nExercice sur lequel l'apprenant travaille :\n").append(c.exercise());
        if (c.hint() != null) sb.append("\nIndice prévu par l'enseignant : ").append(c.hint());
        return sb.toString();
    }
}
