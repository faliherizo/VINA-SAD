package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.domain.identite.AnnuaireDesAdministrateurs;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import java.util.List;

/**
 * US-102 — l'exploitant voit qui administre un établissement, et rien d'autre.
 *
 * <p>La vue ne porte ni rôle clinique ni date de connexion : savoir qu'un établissement a un
 * administrateur actif suffit à l'exploitant pour l'accompagner, et il n'a pas à connaître
 * l'activité de ce compte.
 */
public class ListerLesAdministrateursDUnEtablissement {

    private final DepotEtablissements etablissements;
    private final AnnuaireDesAdministrateurs annuaire;

    public ListerLesAdministrateursDUnEtablissement(DepotEtablissements etablissements,
                                                    AnnuaireDesAdministrateurs annuaire) {
        this.etablissements = etablissements;
        this.annuaire = annuaire;
    }

    public record VueAdministrateur(String identifiant, String nomAffichage, boolean actif,
                                    boolean motDePasseAChanger) {
    }

    public List<VueAdministrateur> executer(ContexteAutorisation contexte, String code) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        IdentifiantEtablissement etablissement = new IdentifiantEtablissement(code);
        if (etablissements.parIdentifiant(etablissement).isEmpty()) {
            throw new RessourceIntrouvable("refus.application.identite.aucun-etablissement-inscrit-sous-code",
                    "Aucun établissement inscrit sous le code « {{code}} ».",
                    ParametreDeRefus.texte("code", String.valueOf(code)));
        }
        return annuaire.administrateursDe(etablissement).stream()
                .map(ListerLesAdministrateursDUnEtablissement::versVue)
                .toList();
    }

    private static VueAdministrateur versVue(CompteUtilisateur compte) {
        return new VueAdministrateur(compte.identifiant(), compte.nomAffichage(),
                compte.estActif(), compte.motDePasseAChanger());
    }
}
