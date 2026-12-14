package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.consentement.SeuilDAge;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationDeModule;
import ca.vinaitsolution.telesoin.domain.usager.PolitiqueDeRepresentation;
import java.util.List;

/**
 * La politique de représentation, lue dans cinq paramètres du module « usager » (US-646, DYN-05, ADR-0263). Les défauts
 * sont ceux de l'étude (`compte-de-l-usager.md`, § 3.2), documentés et modifiables par l'établissement; les réponses de
 * l'organisme sont attendues pour l'accès du parent après le seuil (Q-638b) et pour la fréquence de revue (Q-638c).
 */
public final class ReglesDeLaRepresentationParParametres implements ReglesDeLaRepresentation {

    public static final String MODULE = "usager";
    public static final String SEUIL = "seuilDAgeDuCompteDeLUsager";
    public static final String DELAI_DE_REVUE = "delaiDeRevueDeLaRepresentationEnMois";
    public static final String PREAVIS_DE_REVUE = "preavisDeRevueDeLaRepresentationEnJours";
    public static final String ACCES_DU_PARENT = "accesDuParentApresLeSeuil";
    public static final String RETRAIT_A_L_ECHEANCE = "retraitDeLaRepresentationALEcheance";

    private final ParametresDEtablissement parametres;

    public ReglesDeLaRepresentationParParametres(ParametresDEtablissement parametres) {
        this.parametres = parametres;
    }

    /** Les paramètres que le module « usager » déclare. */
    public static List<ChampDeConfiguration> champs() {
        PolitiqueDeRepresentation defaut = PolitiqueDeRepresentation.parDefaut();
        return List.of(
                ChampDeConfiguration.entier(SEUIL, SeuilDAge.ANS_MINIMUM, SeuilDAge.ANS_MAXIMUM,
                        SeuilDAge.ANS_PAR_DEFAUT),
                ChampDeConfiguration.entier(DELAI_DE_REVUE, PolitiqueDeRepresentation.MOIS_MINIMUM,
                        PolitiqueDeRepresentation.MOIS_MAXIMUM, PolitiqueDeRepresentation.MOIS_PAR_DEFAUT),
                ChampDeConfiguration.entier(PREAVIS_DE_REVUE, PolitiqueDeRepresentation.PREAVIS_MINIMUM,
                        PolitiqueDeRepresentation.PREAVIS_MAXIMUM, PolitiqueDeRepresentation.PREAVIS_PAR_DEFAUT),
                ChampDeConfiguration.booleen(ACCES_DU_PARENT, defaut.accesDuParentApresLeSeuil()),
                ChampDeConfiguration.booleen(RETRAIT_A_L_ECHEANCE, defaut.retraitALEcheance()));
    }

    @Override
    public PolitiqueDeRepresentation retenue(IdentifiantEtablissement etablissement) {
        ConfigurationDeModule configuration = parametres.enVigueur(etablissement, MODULE);
        PolitiqueDeRepresentation defaut = PolitiqueDeRepresentation.parDefaut();
        return new PolitiqueDeRepresentation(
                new SeuilDAge(entier(configuration, SEUIL, defaut.seuil().ans())),
                entier(configuration, DELAI_DE_REVUE, defaut.delaiDeRevueEnMois()),
                entier(configuration, PREAVIS_DE_REVUE, defaut.preavisDeRevueEnJours()),
                booleen(configuration, ACCES_DU_PARENT, defaut.accesDuParentApresLeSeuil()),
                booleen(configuration, RETRAIT_A_L_ECHEANCE, defaut.retraitALEcheance()));
    }

    private static int entier(ConfigurationDeModule configuration, String cle, int defaut) {
        return configuration.valeur(cle).map(Integer::parseInt).orElse(defaut);
    }

    private static boolean booleen(ConfigurationDeModule configuration, String cle, boolean defaut) {
        return configuration.valeur(cle).map(Boolean::parseBoolean).orElse(defaut);
    }
}
