package ca.vinaitsolution.telesoin.domain.chronologie;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Un élément de la chronologie du dossier (critère 3.6 du Devis, ADR-0042) : une vue, jamais une copie.
 *
 * <p>Il est construit à chaque lecture, par la source qui tient la donnée, à partir de ses propres
 * objets; rien ne le conserve. Une chronologie tenue à part contredirait tôt ou tard les volets qu'elle
 * résume, et ferait douter des deux.
 *
 * @param reference   ce qu'est l'élément, et où il se trouve
 * @param contenu     ce qu'on en lit
 * @param imputation  qui, quelle équipe, et ses deux dates
 * @param annotations ses signalements, ses compléments, et l'élément auquel il est lié
 */
public record ElementDeChronologie(Reference reference, Contenu contenu, Imputation imputation,
                                   Annotations annotations) {

    static final int TITRE_MAXIMAL = 300;

    /**
     * @param identifiant identifiant de la donnée dans sa source; unique dans sa rubrique
     * @param rubrique    la source qui l'a rendu
     */
    public record Reference(String identifiant, RubriqueDuDossier rubrique) {

        public Reference {
            if (identifiant == null || identifiant.isBlank() || rubrique == null) {
                throw new RegleMetierViolee("refus.domaine.chronologie.element-dossier-nomme-rubrique-identifiant",
                        "Un élément du dossier nomme sa rubrique et son identifiant.");
            }
        }

        /** Unique dans tout le dossier : deux sources peuvent partager une forme d'identifiant. */
        public String cle() {
            return rubrique.name() + ":" + identifiant;
        }
    }

    /** @param detail ce qui suit le titre; absent si la source n'a rien de plus à dire */
    public record Contenu(String titre, String detail) {

        public Contenu {
            if (titre == null || titre.isBlank()) {
                throw new RegleMetierViolee("refus.domaine.chronologie.element-chronologie-porte-titre",
                        "Un élément de la chronologie porte un titre.");
            }
            titre = titre.strip();
            if (titre.length() > TITRE_MAXIMAL) {
                titre = titre.substring(0, TITRE_MAXIMAL - 1) + "…";
            }
            detail = detail == null || detail.isBlank() ? null : detail.strip();
        }
    }

    /**
     * La date d'effet ordonne la chronologie : la survenue clinique, non la saisie. Une note consignée le
     * lendemain se range au jour de la visite; la date de consignation reste lisible à côté.
     *
     * @param auteur    qui l'a consigné; absent d'un élément que le code a fait naître (mesure reçue)
     * @param equipe    l'équipe qui en répond, si la source en connaît une
     * @param effetA    quand c'est arrivé
     * @param consigneA quand ce fut écrit
     */
    public record Imputation(String auteur, Optional<IdentifiantEquipe> equipe, Instant effetA, Instant consigneA) {

        public Imputation {
            if (effetA == null || consigneA == null) {
                throw new RegleMetierViolee("refus.domaine.chronologie.element-chronologie-porte-date-effet-date-consignation",
                        "Un élément de la chronologie porte sa date d'effet et sa date de "
                        + "consignation.");
            }
            auteur = auteur == null || auteur.isBlank() ? null : auteur.strip();
            equipe = equipe == null ? Optional.empty() : equipe;
        }
    }

    /**
     * @param lieA       identifiant de l'élément de la même rubrique auquel celui-ci renvoie (la note rectifiée)
     * @param prestation le service et les actes réalisés que l'élément porte, s'il en porte
     */
    public record Annotations(Set<Signalement> signalements, List<ComplementDElement> complements,
                              Optional<String> lieA, Prestation prestation) {

        public static final Annotations AUCUNE = new Annotations(Set.of(), List.of(), Optional.empty(),
                Prestation.AUCUNE);

        public Annotations(Set<Signalement> signalements, List<ComplementDElement> complements,
                           Optional<String> lieA) {
            this(signalements, complements, lieA, Prestation.AUCUNE);
        }

        public Annotations {
            signalements = signalements == null || signalements.isEmpty() ? Set.of()
                    : Collections.unmodifiableSet(EnumSet.copyOf(signalements));
            complements = complements == null ? List.of() : List.copyOf(complements);
            lieA = lieA == null ? Optional.empty() : lieA;
            prestation = prestation == null ? Prestation.AUCUNE : prestation;
        }
    }

    public ElementDeChronologie {
        if (reference == null || contenu == null || imputation == null) {
            throw new RegleMetierViolee("refus.domaine.chronologie.element-chronologie-reference-contenu-imputation",
                    "Un élément de la chronologie a sa référence, son contenu et son "
                    + "imputation.");
        }
        annotations = annotations == null ? Annotations.AUCUNE : annotations;
    }

    /** Un élément sans signalement ni complément. */
    public static ElementDeChronologie de(Reference reference, Contenu contenu, Imputation imputation) {
        return new ElementDeChronologie(reference, contenu, imputation, Annotations.AUCUNE);
    }

    /** Le même élément, signalé en plus. */
    public ElementDeChronologie signale(Signalement signalement) {
        Set<Signalement> signalements = EnumSet.of(signalement);
        signalements.addAll(annotations.signalements());
        return new ElementDeChronologie(reference, contenu, imputation,
                new Annotations(signalements, annotations.complements(), annotations.lieA(),
                        annotations.prestation()));
    }

    /** Le même élément, avec un complément de plus, à la suite des autres. */
    public ElementDeChronologie complete(ComplementDElement complement) {
        List<ComplementDElement> complements = new ArrayList<>(annotations.complements());
        complements.add(complement);
        return new ElementDeChronologie(reference, contenu, imputation,
                new Annotations(annotations.signalements(), complements, annotations.lieA(),
                        annotations.prestation()));
    }

    /** Le même élément, lié à un autre de sa rubrique. */
    public ElementDeChronologie lie(String identifiant) {
        return new ElementDeChronologie(reference, contenu, imputation,
                new Annotations(annotations.signalements(), annotations.complements(), Optional.of(identifiant),
                        annotations.prestation()));
    }

    /** Le même élément, avec le service et les actes réalisés qu'il porte. */
    public ElementDeChronologie porte(Prestation prestation) {
        return new ElementDeChronologie(reference, contenu, imputation,
                new Annotations(annotations.signalements(), annotations.complements(), annotations.lieA(),
                        prestation));
    }

    public Prestation prestation() {
        return annotations.prestation();
    }

    public RubriqueDuDossier rubrique() {
        return reference.rubrique();
    }

    public Instant effetA() {
        return imputation.effetA();
    }

    /** Ce dans quoi cherche le filtre « texte » : titre, détail et compléments. */
    String texteCherchable() {
        StringBuilder texte = new StringBuilder(contenu.titre());
        if (contenu.detail() != null) {
            texte.append('\n').append(contenu.detail());
        }
        annotations.complements().forEach(complement -> texte.append('\n').append(complement.texte()));
        return texte.toString();
    }
}
