package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tenant.CompteurDeLicences;
import ca.vinaitsolution.telesoin.domain.tenant.ContratDeLicence;
import ca.vinaitsolution.telesoin.domain.tenant.DepotContrats;
import java.util.Set;

/**
 * Plafond de licences du contrat (DYN-SA-08, Contrat 9.04) : aucun compte de plus qui consomme une
 * licence une fois le plafond atteint.
 *
 * <p>La seule dérogation est de relever le plafond, ce que fait l'exploitation selon le bon de
 * commande — jamais l'administration de l'établissement en ouvrant « juste un compte de plus ».
 */
public class PlafondDesLicences {

    private final DepotContrats contrats;
    private final CompteurDeLicences compteur;

    public PlafondDesLicences(DepotContrats contrats, CompteurDeLicences compteur) {
        this.contrats = contrats;
        this.compteur = compteur;
    }

    public void exigerUnePlaceLibre(IdentifiantEtablissement etablissement, Set<Role> roles) {
        if (roles.stream().noneMatch(Role::consommeUneLicenceDIntervenant)) {
            return;
        }
        contrats.de(etablissement)
                .map(contrat -> contrat.etatDesLicences(compteur.consommees(etablissement)))
                .filter(ContratDeLicence.EtatDesLicences::atteint)
                .ifPresent(etat -> {
                    throw new RegleMetierViolee("refus.application.identite.plafond-licences-contrat-atteint-compte-plus-suppose",
                            "Le plafond de {{etat}} licences du contrat est atteint : un compte de plus suppose de relever le plafond, selon le bon de commande.",
                            ParametreDeRefus.texte("etat", String.valueOf(etat.plafond())));
                });
    }
}
