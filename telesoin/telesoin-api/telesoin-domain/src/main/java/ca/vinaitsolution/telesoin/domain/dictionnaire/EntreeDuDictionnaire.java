package ca.vinaitsolution.telesoin.domain.dictionnaire;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * La fiche du dictionnaire des interventions et des services (critère 11.4 du Devis, ADR-0034).
 *
 * <p>Elle <strong>complète</strong> une valeur de référentiel existante — un type d'intervention, un
 * service offert — sans la dupliquer : le code, les libellés, l'ordre, l'activation et le code externe
 * restent au référentiel, administré à l'écran des référentiels. La fiche y ajoute ce que le référentiel
 * ne sait pas porter : la définition opérationnelle, l'unité de mesure dans laquelle on la compte, la
 * durée normée s'il y en a une, la période de validité de cette définition, et les correspondances vers
 * les nomenclatures de l'établissement (plusieurs, chacune datée).
 *
 * <p>Aucune unité, durée ni code n'est fourni d'office : ce sont des données de l'établissement, et un
 * chiffre inventé ferait un rapport faux.
 */
public record EntreeDuDictionnaire(UUID identifiant, IdentifiantEtablissement etablissement, String typeReferentiel,
                                   IdentifiantValeur valeur, Definition definition, List<Correspondance> correspondances,
                                   String modifieePar, Instant modifieeA) {

    /** Les référentiels que le dictionnaire documente — ceux que lisent les rapports d'activité et de délais. */
    public static final List<String> TYPES_DOCUMENTES = List.of("type-d-intervention", "service-offert");
    /** Référentiel des unités de mesure (Liquibase 081). */
    public static final String REFERENTIEL_DES_UNITES = "unite-de-mesure";
    /** Référentiel des nomenclatures externes (Liquibase 081). */
    public static final String REFERENTIEL_DES_NOMENCLATURES = "nomenclature-externe";

    private static final int DUREE_AU_PLUS = 1440;

    /**
     * Ce que dit la fiche.
     *
     * @param unite              valeur du référentiel des unités, {@code null} si non précisée
     * @param dureeNormeeMinutes durée normée d'une occurrence, {@code null} s'il n'y en a pas
     */
    public record Definition(String texte, IdentifiantValeur unite, Integer dureeNormeeMinutes,
                             PeriodeDeValidite validite) {

        public Definition {
            if (texte == null || texte.isBlank()) {
                throw new RegleMetierViolee("refus.domaine.dictionnaire.fiche-dictionnaire-porte-definition",
                        "Une fiche du dictionnaire porte une définition.");
            }
            texte = texte.strip();
            if (texte.length() > 2000) {
                throw new RegleMetierViolee("refus.domaine.dictionnaire.definition-depasse-2000-caracteres",
                        "Une définition ne dépasse pas 2000 caractères.");
            }
            if (dureeNormeeMinutes != null && (dureeNormeeMinutes < 1 || dureeNormeeMinutes > DUREE_AU_PLUS)) {
                throw new RegleMetierViolee("refus.domaine.dictionnaire.duree-normee-va-1-1440-minutes",
                        "Une durée normée va de 1 à 1440 minutes.");
            }
            if (validite == null) {
                throw new RegleMetierViolee("refus.domaine.dictionnaire.definition-periode-validite",
                        "Une définition a une période de validité.");
            }
        }

        public Optional<IdentifiantValeur> uniteEventuelle() {
            return Optional.ofNullable(unite);
        }
    }

    public EntreeDuDictionnaire {
        if (identifiant == null || etablissement == null || valeur == null || definition == null) {
            throw new RegleMetierViolee("refus.domaine.dictionnaire.fiche-dictionnaire-porte-identifiant-etablissement-valeur-definition",
                    "Une fiche du dictionnaire porte son identifiant, son établissement, "
                    + "sa valeur et sa définition.");
        }
        if (!TYPES_DOCUMENTES.contains(typeReferentiel)) {
            throw new RegleMetierViolee("refus.domaine.dictionnaire.dictionnaire-documente-non",
                    "Le dictionnaire documente {{typesDocumentes}}, non « {{typeReferentiel}} ».",
                    ParametreDeRefus.texte("typesDocumentes", String.valueOf(TYPES_DOCUMENTES)),
                    ParametreDeRefus.texte("typeReferentiel", String.valueOf(typeReferentiel)));
        }
        correspondances = List.copyOf(correspondances == null ? List.of() : correspondances);
        if (modifieePar == null || modifieePar.isBlank() || modifieeA == null) {
            throw new RegleMetierViolee("refus.domaine.dictionnaire.fiche-dictionnaire-dit-qui-modifiee-quand",
                    "Une fiche du dictionnaire dit qui l'a modifiée, et quand.");
        }
    }

    /** La fiche d'une valeur qui n'en avait pas. */
    public static EntreeDuDictionnaire nouvelle(UUID identifiant, IdentifiantEtablissement etablissement,
                                                String typeReferentiel, IdentifiantValeur valeur,
                                                Definition definition, String auteur, Instant maintenant) {
        return new EntreeDuDictionnaire(identifiant, etablissement, typeReferentiel, valeur, definition, List.of(),
                auteur, maintenant);
    }

    /** La même fiche, à la définition remplacée; ses correspondances ne changent pas. */
    public EntreeDuDictionnaire definir(Definition nouvelle, String auteur, Instant maintenant) {
        return new EntreeDuDictionnaire(identifiant, etablissement, typeReferentiel, valeur, nouvelle,
                correspondances, auteur, maintenant);
    }

    /**
     * Ajoute une correspondance. Une nomenclature n'a qu'un code pour une valeur à un moment donné : une
     * correspondance qui en chevaucherait une autre de la même nomenclature est refusée — il faut d'abord
     * fermer l'ancienne.
     */
    public EntreeDuDictionnaire ajouter(Correspondance nouvelle) {
        for (Correspondance existante : correspondances) {
            if (existante.identifiant().equals(nouvelle.identifiant())) {
                throw new RegleMetierViolee("refus.domaine.dictionnaire.correspondance-existe-deja",
                        "Cette correspondance existe déjà.");
            }
            if (existante.chevauche(nouvelle)) {
                throw new RegleMetierViolee("refus.domaine.dictionnaire.nomenclature-deja-code-periode-fermez-avant-ajouter",
                        "La nomenclature a déjà le code « {{existante}} » sur cette période : fermez-le avant d'en ajouter un autre.",
                        ParametreDeRefus.texte("existante", String.valueOf(existante.code())));
            }
        }
        List<Correspondance> toutes = new ArrayList<>(correspondances);
        toutes.add(nouvelle);
        return new EntreeDuDictionnaire(identifiant, etablissement, typeReferentiel, valeur, definition, toutes,
                nouvelle.ajouteePar(), nouvelle.ajouteeA());
    }

    /** Ferme une correspondance ce jour-là : elle reste lisible pour les périodes passées. */
    public EntreeDuDictionnaire fermer(UUID correspondance, LocalDate le, String auteur, Instant maintenant) {
        Correspondance visee = correspondance(correspondance);
        return remplacer(visee, visee.fermerLe(le), auteur, maintenant);
    }

    /**
     * Retire une correspondance saisie par erreur, dont le premier jour n'est pas passé : elle reste lisible, ne
     * vaut aucun jour, et sa nomenclature peut recevoir le bon code dès aujourd'hui.
     */
    public EntreeDuDictionnaire retirer(UUID correspondance, LocalDate aujourdHui, String auteur, Instant maintenant) {
        Correspondance visee = correspondance(correspondance);
        return remplacer(visee, visee.retirer(aujourdHui, new Correspondance.Retrait(auteur, maintenant)), auteur,
                maintenant);
    }

    /** Les correspondances qui valent ce jour-là. */
    public List<Correspondance> enVigueurLe(LocalDate jour) {
        return correspondances.stream().filter(c -> c.couvre(jour)).toList();
    }

    private Correspondance correspondance(UUID identifiantDeLaCorrespondance) {
        return correspondances.stream().filter(c -> c.identifiant().equals(identifiantDeLaCorrespondance))
                .findFirst().orElseThrow(() -> new RessourceIntrouvable("refus.domaine.dictionnaire.correspondance-introuvable",
                        "Correspondance introuvable : {{correspondance}}",
                        ParametreDeRefus.texte("correspondance", String.valueOf(identifiantDeLaCorrespondance))));
    }

    private EntreeDuDictionnaire remplacer(Correspondance avant, Correspondance apres, String auteur,
                                           Instant maintenant) {
        List<Correspondance> toutes = new ArrayList<>();
        for (Correspondance existante : correspondances) {
            toutes.add(existante == avant ? apres : existante);
        }
        return new EntreeDuDictionnaire(identifiant, etablissement, typeReferentiel, valeur, definition, toutes,
                auteur, maintenant);
    }
}
