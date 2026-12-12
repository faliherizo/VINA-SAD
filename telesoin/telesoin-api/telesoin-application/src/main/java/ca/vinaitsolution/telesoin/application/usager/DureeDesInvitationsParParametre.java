package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.usager.DureeDeLInvitation;

/**
 * La durée de vie d'une invitation au portail, lue dans le paramètre {@value #PARAMETRE} du module « usager » (US-642,
 * DYN-05, ADR-0244), en heures, en vigueur au jour du calendrier de l'établissement. 72 heures par défaut.
 */
public final class DureeDesInvitationsParParametre implements DureesDesInvitations {

    public static final String MODULE = "usager";
    public static final String PARAMETRE = "dureeDeLInvitationAuPortailEnHeures";

    private final ParametresDEtablissement parametres;

    public DureeDesInvitationsParParametre(ParametresDEtablissement parametres) {
        this.parametres = parametres;
    }

    /** Le paramètre que le module « usager » déclare. */
    public static ChampDeConfiguration champ() {
        return ChampDeConfiguration.entier(PARAMETRE, DureeDeLInvitation.HEURES_MINIMUM,
                DureeDeLInvitation.HEURES_MAXIMUM, DureeDeLInvitation.HEURES_PAR_DEFAUT);
    }

    @Override
    public DureeDeLInvitation retenue(IdentifiantEtablissement etablissement) {
        return parametres.enVigueur(etablissement, MODULE).valeur(PARAMETRE).map(Integer::parseInt)
                .map(DureeDeLInvitation::enHeures).orElseGet(DureeDeLInvitation::parDefaut);
    }
}
