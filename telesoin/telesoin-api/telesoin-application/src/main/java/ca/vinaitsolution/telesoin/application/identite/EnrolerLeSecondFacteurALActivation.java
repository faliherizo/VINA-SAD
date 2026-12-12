package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.List;
import java.util.Set;

/**
 * L'enrôlement du second facteur à la fin de l'activation d'une invitation au portail (US-643, ADR-0244), avant toute
 * session : le compte vient d'être ouvert, son identifiant de connexion est retenu dans la session HTTP d'activation,
 * jamais fourni par le navigateur.
 *
 * <p>Les gestes sont ceux de « Mon compte » ({@link GererLeSecondFacteur}), sous un contexte qui nomme le compte par son
 * identifiant de connexion — celui que la connexion relit pour exiger le facteur —, et non par son identité métier :
 * pour un usager, c'est l'UUID de sa fiche.
 */
public class EnrolerLeSecondFacteurALActivation {

    private final DepotComptes comptes;
    private final GererLeSecondFacteur secondFacteur;

    public EnrolerLeSecondFacteurALActivation(DepotComptes comptes, GererLeSecondFacteur secondFacteur) {
        this.comptes = comptes;
        this.secondFacteur = secondFacteur;
    }

    /** Amorce : le secret et l'adresse que lit un code graphique, pour le compte tout juste ouvert. */
    public GererLeSecondFacteur.Amorce amorcer(String compteOuvert) {
        return secondFacteur.amorcer(contexteDu(compteOuvert));
    }

    /** Confirme l'amorce par un premier code et rend les codes de secours, une seule fois. */
    public List<String> confirmer(String compteOuvert, String code) {
        return secondFacteur.confirmer(contexteDu(compteOuvert), code);
    }

    private ContexteAutorisation contexteDu(String identifiant) {
        CompteUtilisateur compte = comptes.parIdentifiantDeConnexion(identifiant).filter(CompteUtilisateur::estActif)
                .orElseThrow(() -> new AccesRefuse("refus.application.identite.aucune-activation-en-cours",
                        "Aucune activation en cours. Reprenez depuis le lien reçu."));
        return new ContexteAutorisation(compte.identifiant(), compte.etablissement(), Set.of(), compte.roles());
    }
}
