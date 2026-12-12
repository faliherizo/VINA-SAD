package ca.vinaitsolution.telesoin.domain.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Les règles et accès propres à un type de prestataire du continuum (critère 8.3 du Devis, ADR-0141) : ce que ses
 * comptes ouvrent au portail, ce qu'ils voient du dossier, à quelles conditions. L'établissement les écrit; le code
 * ne connaît aucun type par son code, il applique les règles du type du partenaire.
 *
 * <p><strong>Refus par défaut.</strong> Un type sans règles a les {@linkplain #fermees() règles fermées} : aucune
 * fonction, aucune pièce, aucun renseignement, aucun compte. Ce qui n'est pas nommé ici reste fermé.
 *
 * @param fonctions                   les fonctions du portail ouvertes; aucune : pas de portail
 * @param renseignements              les renseignements du dossier montrés (minimum nécessaire)
 * @param piecesVisibles              les catégories de pièces jointes que l'équipe peut ouvrir et que le partenaire lit
 * @param piecesDeposables            les catégories où une pièce déposée par le partenaire peut être versée au dossier
 * @param dureeMaximaleDuMandat       en jours depuis la confiance du mandat; vide : sans limite, par choix explicite
 * @param secondFacteur               le second facteur que ses comptes doivent avoir actif; jamais « aucun » (Q16 de
 *                                    l'addenda no 3, ADR-0234); vide : {@linkplain SecondFacteurExige#parDefaut() celui
 *                                    de la plateforme}
 * @param plages                      les plages horaires d'accès, à l'heure de l'établissement; aucune : aucune heure
 * @param comptesMaximum              les comptes actifs rattachés à un même partenaire; vide : sans limite
 * @param approbationDesServicesDeclares vrai si l'équipe reconnaît ou conteste chaque service déclaré
 */
public record ReglesDuTypeDePartenaire(Set<FonctionDuPortail> fonctions, Set<RenseignementDuDossier> renseignements,
                                       Set<IdentifiantValeur> piecesVisibles, Set<IdentifiantValeur> piecesDeposables,
                                       Optional<Integer> dureeMaximaleDuMandat, SecondFacteurExige secondFacteur,
                                       List<PlageDAcces> plages, Optional<Integer> comptesMaximum,
                                       boolean approbationDesServicesDeclares) {

    static final int DUREE_MAXIMALE_EN_JOURS = 3650;
    static final int COMPTES_MAXIMUM = 10_000;
    static final int PLAGES_MAXIMUM = 28;

    public ReglesDuTypeDePartenaire {
        fonctions = fonctions == null || fonctions.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(fonctions));
        renseignements = renseignements == null || renseignements.isEmpty() ? Set.of()
                : Set.copyOf(EnumSet.copyOf(renseignements));
        piecesVisibles = piecesVisibles == null ? Set.of() : Set.copyOf(piecesVisibles);
        piecesDeposables = piecesDeposables == null ? Set.of() : Set.copyOf(piecesDeposables);
        dureeMaximaleDuMandat = dureeMaximaleDuMandat == null ? Optional.empty() : dureeMaximaleDuMandat;
        comptesMaximum = comptesMaximum == null ? Optional.empty() : comptesMaximum;
        secondFacteur = secondFacteur == null ? SecondFacteurExige.parDefaut() : secondFacteur;
        plages = plages == null ? List.of() : List.copyOf(plages);
        if (dureeMaximaleDuMandat.filter(jours -> jours < 1 || jours > DUREE_MAXIMALE_EN_JOURS).isPresent()) {
            throw new RegleMetierViolee("refus.domaine.partenaire.duree-maximale-mandat-entre-bornes",
                    "La durée maximale d'un mandat va de 1 à {{maximum}} jours.",
                    ParametreDeRefus.nombre("maximum", DUREE_MAXIMALE_EN_JOURS));
        }
        if (comptesMaximum.filter(comptes -> comptes < 0 || comptes > COMPTES_MAXIMUM).isPresent()) {
            throw new RegleMetierViolee("refus.domaine.partenaire.comptes-maximum-entre-bornes",
                    "Le nombre maximal de comptes va de 0 à {{maximum}}.",
                    ParametreDeRefus.nombre("maximum", COMPTES_MAXIMUM));
        }
        if (plages.size() > PLAGES_MAXIMUM) {
            throw new RegleMetierViolee("refus.domaine.partenaire.plages-d-acces-au-plus",
                    "Un type a au plus {{maximum}} plages d'accès.", ParametreDeRefus.nombre("maximum", PLAGES_MAXIMUM));
        }
    }

    /** Les règles d'un type que l'établissement n'a pas encore réglé : tout fermé, second facteur exigé. */
    public static ReglesDuTypeDePartenaire fermees() {
        return new ReglesDuTypeDePartenaire(Set.of(), Set.of(), Set.of(), Set.of(), Optional.empty(),
                SecondFacteurExige.parDefaut(), List.of(), Optional.of(0), true);
    }

    /** Vrai si le type ouvre au moins une fonction : ses partenaires ont un portail. */
    public boolean ouvreLePortail() {
        return !fonctions.isEmpty();
    }

    public boolean ouvre(FonctionDuPortail fonction) {
        return fonctions.contains(fonction);
    }

    public boolean montre(RenseignementDuDossier renseignement) {
        return renseignements.contains(renseignement);
    }

    public boolean pieceVisible(IdentifiantValeur categorie) {
        return piecesVisibles.contains(categorie);
    }

    public boolean pieceDeposable(IdentifiantValeur categorie) {
        return piecesDeposables.contains(categorie);
    }

    /** Refuse le geste si la fonction n'est pas ouverte au type. */
    public void exigerLaFonction(FonctionDuPortail fonction) {
        if (!ouvre(fonction)) {
            throw new AccesRefuse("refus.domaine.partenaire.fonction-fermee-au-type",
                    "Cette fonction du portail n'est pas ouverte à votre type de partenaire ({{fonction}}) : "
                    + "adressez-vous à l'établissement.", ParametreDeRefus.texte("fonction", fonction.name()));
        }
    }

    /** Vrai si les conditions d'accès du type sont remplies : ce que {@link #exigerLesConditionsDAcces} vérifie. */
    public boolean accesPermis(LocalDateTime heureLocale, boolean secondFacteurActif) {
        return secondFacteurActif && plages.stream().anyMatch(plage -> plage.couvre(heureLocale));
    }

    /**
     * Refuse l'ouverture du portail hors des conditions d'accès : second facteur absent — tout compte de partenaire
     * en exige un, quel que soit son type (Q16 de l'addenda no 3, ADR-0234) —, ou heure hors de toute plage d'accès
     * du type.
     *
     * @param heureLocale        l'instant présent, à l'heure de l'établissement
     * @param secondFacteurActif vrai si le compte a un second facteur actif
     */
    public void exigerLesConditionsDAcces(LocalDateTime heureLocale, boolean secondFacteurActif) {
        if (!secondFacteurActif) {
            throw new AccesRefuse("refus.domaine.partenaire.second-facteur-obligatoire-aux-partenaires",
                    "Tout compte de partenaire exige un second facteur : reconnectez-vous et activez-le à l'écran "
                    + "qui vous est présenté.");
        }
        if (plages.stream().noneMatch(plage -> plage.couvre(heureLocale))) {
            throw new AccesRefuse("refus.domaine.partenaire.hors-des-plages-d-acces",
                    "Le portail n'est pas ouvert à votre type de partenaire à cette heure : revenez pendant une plage "
                    + "d'accès de l'établissement.");
        }
    }

    /** Vrai si le mandat, confié à cet instant, reste dans la durée maximale du type. */
    public boolean mandatDansLaDuree(Instant confieLe, Instant maintenant) {
        return dureeMaximaleDuMandat.map(jours -> maintenant.isBefore(confieLe.plus(Duration.ofDays(jours))))
                .orElse(true);
    }

    /** Refuse un geste sur un mandat qui a dépassé la durée maximale du type. */
    public void exigerLeMandatDansLaDuree(Instant confieLe, Instant maintenant) {
        if (!mandatDansLaDuree(confieLe, maintenant)) {
            throw new RegleMetierViolee("refus.domaine.partenaire.mandat-au-dela-de-la-duree-du-type",
                    "Ce mandat a dépassé la durée maximale admise pour votre type de partenaire ({{jours}} jours) : "
                    + "l'établissement doit le reconduire.",
                    ParametreDeRefus.nombre("jours", dureeMaximaleDuMandat.orElseThrow()));
        }
    }

    /** Refuse de verser au dossier une pièce déposée dans une catégorie que le type n'admet pas. */
    public void exigerDeposable(IdentifiantValeur categorie) {
        if (!pieceDeposable(categorie)) {
            throw new RegleMetierViolee("refus.domaine.partenaire.categorie-non-deposable-pour-le-type",
                    "Cette catégorie n'est pas admise pour les pièces déposées par ce type de partenaire.");
        }
    }

    /** Refuse d'ouvrir au partenaire une pièce d'une catégorie que son type ne voit pas. */
    public void exigerVisible(IdentifiantValeur categorie) {
        if (!pieceVisible(categorie)) {
            throw new RegleMetierViolee("refus.domaine.partenaire.categorie-non-visible-pour-le-type",
                    "Les pièces de cette catégorie ne s'ouvrent pas à ce type de partenaire.");
        }
    }

    /** Refuse de rattacher un compte de plus à un partenaire qui a déjà le maximum de son type. */
    public void exigerUnCompteDePlus(long comptesActifs) {
        if (comptesMaximum.filter(maximum -> comptesActifs >= maximum).isPresent()) {
            throw new RegleMetierViolee("refus.domaine.partenaire.comptes-maximum-du-type-atteint",
                    "Ce partenaire a déjà le nombre maximal de comptes de son type ({{maximum}}) : retirez-en un "
                    + "d'abord.", ParametreDeRefus.nombre("maximum", comptesMaximum.orElseThrow()));
        }
    }
}
