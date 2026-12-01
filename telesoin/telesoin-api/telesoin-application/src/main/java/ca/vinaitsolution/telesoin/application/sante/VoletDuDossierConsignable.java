package ca.vinaitsolution.telesoin.application.sante;

import ca.vinaitsolution.telesoin.application.exercice.CatalogueDeConsignation;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Catalogue d'un volet du dossier de santé qu'une règle de consignation peut désigner (Devis 4.1, US-452) :
 * la liste des problèmes de santé, le volet allergique, le profil médicamenteux, les consultations, ou le suivi infirmier
 * de la médication (US-561, ADR-0176).
 *
 * <p>Chaque volet n'offre qu'une référence, le volet entier ({@link NatureDeConsignation#REFERENCE_DU_VOLET}) :
 * l'établissement décide quels champs d'exercice tiennent ce volet, à chaque écriture — création, résolution
 * ou révision, retrait ou arrêt, conclusion ou rectification.
 */
public final class VoletDuDossierConsignable implements CatalogueDeConsignation {

    private static final Map<NatureDeConsignation, String> LIBELLES = Map.of(
            NatureDeConsignation.PROBLEME_DE_SANTE, "Liste des problèmes de santé",
            NatureDeConsignation.ALLERGIE, "Volet allergique",
            NatureDeConsignation.MEDICATION, "Profil médicamenteux",
            NatureDeConsignation.CONSULTATION, "Consultations",
            NatureDeConsignation.SUIVI_DE_LA_MEDICATION, "Suivi infirmier de la médication");

    private final NatureDeConsignation nature;

    /**
     * @throws IllegalArgumentException si la nature n'est pas un volet du dossier de santé : une erreur
     *                                  d'assemblage, non une saisie
     */
    public VoletDuDossierConsignable(NatureDeConsignation nature) {
        if (!LIBELLES.containsKey(nature)) {
            throw new IllegalArgumentException("%s n'est pas un volet du dossier de santé.".formatted(nature));
        }
        this.nature = nature;
    }

    /** Les quatre volets du dossier de santé, dans l'ordre des natures. */
    public static List<CatalogueDeConsignation> lesQuatreVolets() {
        return List.of(new VoletDuDossierConsignable(NatureDeConsignation.PROBLEME_DE_SANTE),
                new VoletDuDossierConsignable(NatureDeConsignation.ALLERGIE),
                new VoletDuDossierConsignable(NatureDeConsignation.MEDICATION),
                new VoletDuDossierConsignable(NatureDeConsignation.CONSULTATION));
    }

    @Override
    public NatureDeConsignation nature() {
        return nature;
    }

    @Override
    public List<ReferenceConsignable> references(IdentifiantEtablissement etablissement) {
        return List.of(new ReferenceConsignable(nature, NatureDeConsignation.REFERENCE_DU_VOLET, LIBELLES.get(nature),
                true));
    }

    @Override
    public String exigerConnue(IdentifiantEtablissement etablissement, String saisie) {
        String reference = Optional.ofNullable(saisie).orElse("").strip().toLowerCase(Locale.ROOT);
        if (!NatureDeConsignation.REFERENCE_DU_VOLET.equals(reference)) {
            throw new RegleMetierViolee("refus.application.sante.designe-rien-regle-volet-dossier-sante-vaut",
                    "« {{saisie}} » ne désigne rien : une règle de ce volet du dossier de santé vaut pour le volet entier (« {{referenceDuVolet}} »).",
                    ParametreDeRefus.texte("saisie", String.valueOf(saisie)),
                    ParametreDeRefus.texte("referenceDuVolet", String.valueOf(NatureDeConsignation.REFERENCE_DU_VOLET)));
        }
        return reference;
    }
}
