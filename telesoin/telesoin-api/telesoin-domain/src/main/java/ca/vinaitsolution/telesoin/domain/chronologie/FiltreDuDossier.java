package ca.vinaitsolution.telesoin.domain.chronologie;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.text.Normalizer;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Les filtres de la chronologie et de l'historique du dossier (critères 3.4 et 3.6 du Devis, ADR-0042) :
 * rubriques, période, auteur, équipe, et un texte cherché dans le titre, le détail et les compléments.
 *
 * <p>Ils se cumulent. Un filtre absent ne retient rien de moins; un ensemble de rubriques vide les retient
 * toutes. L'auteur se compare sans égard à la casse ni aux espaces autour; le texte, sans égard à la casse
 * ni aux accents — « evaluation » trouve « Évaluation », comme on le tape au clavier.
 *
 * @param rubriques  les rubriques retenues; toutes si vide
 * @param periode    la période de la date d'effet (chronologie) ou de consignation (historique)
 * @param provenance l'auteur et l'équipe
 * @param texte      ce que le titre, le détail ou un complément doit contenir
 */
public record FiltreDuDossier(Set<RubriqueDuDossier> rubriques, PeriodeDuDossier periode, Provenance provenance,
                              Optional<String> texte) {

    static final int TEXTE_MAXIMAL = 200;
    private static final Pattern DIACRITIQUES = Pattern.compile("\\p{M}+");

    public static final FiltreDuDossier AUCUN = new FiltreDuDossier(Set.of(), PeriodeDuDossier.TOUTE,
            Provenance.TOUTE, Optional.empty());

    /**
     * @param auteur l'identifiant du compte qui a consigné
     * @param equipe l'équipe qui répond de l'élément; un élément sans équipe n'est alors pas retenu
     */
    public record Provenance(Optional<String> auteur, Optional<IdentifiantEquipe> equipe) {

        public static final Provenance TOUTE = new Provenance(Optional.empty(), Optional.empty());

        public Provenance {
            auteur = auteur == null ? Optional.empty() : auteur.map(String::strip).filter(texte -> !texte.isEmpty());
            equipe = equipe == null ? Optional.empty() : equipe;
        }

        boolean retient(String auteurDeLElement, Optional<IdentifiantEquipe> equipeDeLElement) {
            return auteur.map(attendu -> attendu.equalsIgnoreCase(auteurDeLElement)).orElse(true)
                    && equipe.map(attendue -> equipeDeLElement.filter(attendue::equals).isPresent()).orElse(true);
        }
    }

    public FiltreDuDossier {
        rubriques = rubriques == null || rubriques.isEmpty() ? Set.of()
                : Collections.unmodifiableSet(EnumSet.copyOf(rubriques));
        periode = periode == null ? PeriodeDuDossier.TOUTE : periode;
        provenance = provenance == null ? Provenance.TOUTE : provenance;
        texte = texte == null ? Optional.empty() : texte.map(String::strip).filter(cherche -> !cherche.isEmpty());
        if (texte.filter(cherche -> cherche.length() > TEXTE_MAXIMAL).isPresent()) {
            throw new RegleMetierViolee("Le texte cherché tient en %d caractères.".formatted(TEXTE_MAXIMAL));
        }
    }

    /** Un élément de la chronologie, jugé sur sa date d'effet. */
    public boolean retient(ElementDeChronologie element) {
        return retientLaRubrique(element.rubrique()) && periode.contient(element.effetA())
                && provenance.retient(element.imputation().auteur(), element.imputation().equipe())
                && contientLeTexte(element.texteCherchable());
    }

    /** Une modification de l'historique, jugée sur sa date de consignation; elle n'a pas d'équipe. */
    public boolean retient(ModificationDuDossier modification) {
        return retientLaRubrique(modification.rubrique()) && periode.contient(modification.consigneeA())
                && provenance.retient(modification.auteur(), Optional.empty())
                && contientLeTexte(modification.texteCherchable());
    }

    private boolean retientLaRubrique(RubriqueDuDossier rubrique) {
        return rubriques.isEmpty() || rubriques.contains(rubrique);
    }

    private boolean contientLeTexte(String texteDeLElement) {
        return texte.map(cherche -> sansAccent(texteDeLElement).contains(sansAccent(cherche))).orElse(true);
    }

    static String sansAccent(String texte) {
        return DIACRITIQUES.matcher(Normalizer.normalize(texte, Normalizer.Form.NFD)).replaceAll("")
                .toLowerCase(Locale.CANADA_FRENCH);
    }
}
