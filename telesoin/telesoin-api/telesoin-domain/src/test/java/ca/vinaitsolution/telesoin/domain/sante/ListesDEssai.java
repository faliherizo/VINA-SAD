package ca.vinaitsolution.telesoin.domain.sante;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Valeurs des référentiels du dossier de santé, telles que la migration 059 les sème (FONC-T03) :
 * mêmes libellés, mêmes attributs. Les essais du domaine désignent ainsi une valeur par son
 * identifiant, et les règles la reçoivent lue, avec ses attributs — jamais par son code.
 */
final class ListesDEssai {

    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();
    private static final Map<IdentifiantValeur, ValeurDeReferentiel> LUES = new HashMap<>();

    static final IdentifiantValeur PRESCRIPTION = valeur(0x51, "PRESCRIPTION", "Prescription",
            LigneDeMedication.EXIGE_UN_PRESCRIPTEUR, "true");
    static final IdentifiantValeur DECLARATION_USAGER = valeur(0x52, "DECLARATION_USAGER",
            "Déclaré par la personne", LigneDeMedication.EXIGE_UN_PRESCRIPTEUR, "false");
    static final IdentifiantValeur RELEVE_PHARMACIE = valeur(0x53, "RELEVE_PHARMACIE",
            "Relevé de pharmacie", LigneDeMedication.EXIGE_UN_PRESCRIPTEUR, "false");

    static final IdentifiantValeur MEDICAMENT = valeur(0x61, "MEDICAMENT", "Médicament",
            AllergieOuIntolerance.EST_MEDICAMENTEUSE, "true");
    static final IdentifiantValeur ALIMENT = valeur(0x62, "ALIMENT", "Aliment",
            AllergieOuIntolerance.EST_MEDICAMENTEUSE, "false");

    static final IdentifiantValeur LEGERE = criticite(0x71, "LEGERE", "Légère", 1, false);
    static final IdentifiantValeur MODEREE = criticite(0x72, "MODEREE", "Modérée", 2, false);
    static final IdentifiantValeur SEVERE = criticite(0x73, "SEVERE", "Sévère", 3, false);
    static final IdentifiantValeur POTENTIELLEMENT_FATALE = criticite(0x74, "POTENTIELLEMENT_FATALE",
            "Potentiellement fatale", 4, true);

    static final ValeurDeReferentiel AUCUNE_URGENCE = lue(valeur(0x81, "AUCUNE_URGENCE", "Aucune urgence",
            Consultation.EXIGE_UNE_SUITE, "false"));
    static final ValeurDeReferentiel SURVEILLANCE = lue(valeur(0x82, "SURVEILLANCE", "À surveiller",
            Consultation.EXIGE_UNE_SUITE, "false"));
    static final ValeurDeReferentiel CONSULTATION_SOUS_24H = lue(valeur(0x83, "CONSULTATION_SOUS_24H",
            "Consultation dans les 24 heures", Consultation.EXIGE_UNE_SUITE, "true"));
    static final ValeurDeReferentiel CONSULTATION_IMMEDIATE = lue(valeur(0x84, "CONSULTATION_IMMEDIATE",
            "Consultation immédiate", Consultation.EXIGE_UNE_SUITE, "true"));
    static final ValeurDeReferentiel URGENCE_VITALE = lue(valeur(0x85, "URGENCE_VITALE", "Urgence vitale",
            Consultation.EXIGE_UNE_SUITE, "true"));

    private ListesDEssai() {
    }

    /** La valeur lue, avec ses attributs, de cet identifiant — ce que le référentiel rendrait. */
    static ValeurDeReferentiel lue(IdentifiantValeur id) {
        return id == null ? null : LUES.get(id);
    }

    /** Une valeur nouvelle, créée par l'établissement, avec les attributs qu'il lui donne. */
    static ValeurDeReferentiel nouvelle(String code, String libelle, Map<String, String> attributs) {
        return new ValeurDeReferentiel(new IdentifiantValeur(UUID.randomUUID()), CAPITALE, "essai", code,
                Libelles.francais(libelle), 99, true, null, new TreeMap<>(attributs), null);
    }

    /** Consigne une allergie avec la criticité que sa déclaration référence. */
    static AllergieOuIntolerance consigner(AllergieOuIntolerance.Declaration declaration, String auteur,
                                           Instant maintenant) {
        return AllergieOuIntolerance.consigner(declaration,
                declaration == null ? null : lue(declaration.criticite()), auteur, maintenant);
    }

    /** Révise une allergie : sans criticité nouvelle, celle qu'elle porte est retenue. */
    static void reviser(AllergieOuIntolerance allergie, StatutAllergie statut, IdentifiantValeur criticite,
                        String reaction, String motif, String auteur, Instant maintenant) {
        allergie.reviser(statut, lue(criticite == null ? allergie.criticite() : criticite), reaction, motif,
                auteur, maintenant);
    }

    /** Rapproche une allergie d'un produit, avec la catégorie qu'elle référence. */
    static boolean sOpposeA(AllergieOuIntolerance allergie, String denomination) {
        return allergie.sOpposeA(denomination, lue(allergie.categorie()));
    }

    /** Consigne une ligne de médication avec la source que sa prescription référence. */
    static LigneDeMedication consigner(LigneDeMedication.Prescription prescription, String auteur,
                                       Instant maintenant, String derogation) {
        return LigneDeMedication.consigner(prescription,
                prescription == null ? null : lue(prescription.source()),
                new LigneDeMedication.Consignation(auteur, maintenant, derogation));
    }

    private static IdentifiantValeur criticite(int rang, String code, String libelle, int gravite,
                                               boolean exigeLaReaction) {
        IdentifiantValeur id = new IdentifiantValeur(new UUID(0xD, rang));
        LUES.put(id, new ValeurDeReferentiel(id, CAPITALE, AllergieOuIntolerance.REFERENTIEL_DE_LA_CRITICITE,
                code, Libelles.francais(libelle), gravite, true, null,
                new TreeMap<>(Map.of(AllergieOuIntolerance.RANG_DE_GRAVITE, Integer.toString(gravite),
                        AllergieOuIntolerance.EXIGE_LA_REACTION, Boolean.toString(exigeLaReaction))), null));
        return id;
    }

    private static IdentifiantValeur valeur(int rang, String code, String libelle, String attribut,
                                            String valeur) {
        IdentifiantValeur id = new IdentifiantValeur(new UUID(0xD, rang));
        LUES.put(id, new ValeurDeReferentiel(id, CAPITALE, "essai", code, Libelles.francais(libelle), rang,
                true, null, new TreeMap<>(Map.of(attribut, valeur)), null));
        return id;
    }
}
