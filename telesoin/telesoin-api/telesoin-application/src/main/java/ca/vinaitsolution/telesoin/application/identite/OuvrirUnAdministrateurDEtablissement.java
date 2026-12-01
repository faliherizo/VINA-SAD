package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.application.journal.EtablissementVise;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import ca.vinaitsolution.telesoin.domain.tenant.EtatDuTenant;
import java.time.Clock;
import java.util.EnumSet;

/**
 * US-102 — l'exploitant ouvre un compte d'administration dans un établissement inscrit.
 *
 * <p>C'est la seule porte par laquelle la plateforme crée un compte dans un établissement, et elle
 * est étroite à dessein :
 *
 * <ul>
 *   <li>le rôle accordé n'est <strong>pas un paramètre</strong> : c'est l'administration, rien
 *       d'autre (RG-102-1). L'exploitant ne peut donc pas ouvrir un compte soignant, qui lui
 *       donnerait accès aux dossiers par personne interposée;</li>
 *   <li>l'établissement doit être actif ou en préparation (RG-102-4) : ouvrir un compte dans un établissement
 *       suspendu préparerait un accès que la suspension doit précisément empêcher; en préparation, au contraire,
 *       le premier administrateur fait partie de ce que l'exploitation prépare avant la mise en service (DYN-SA-02,
 *       ADR-0148), et nul ne s'y connecte encore;</li>
 *   <li>le mot de passe est <strong>provisoire</strong> : connu de l'exploitant, il doit être changé
 *       à la première connexion. L'invitation par lien à usage unique, qui évite même ce partage,
 *       viendra avec les gabarits de notification (US-209).</li>
 * </ul>
 */
public class OuvrirUnAdministrateurDEtablissement {

    private final DepotEtablissements etablissements;
    private final DepotComptes comptes;
    private final PolitiqueDesMotsDePasse politique;
    private final Clock horloge;

    public OuvrirUnAdministrateurDEtablissement(DepotEtablissements etablissements,
                                                DepotComptes comptes,
                                                PolitiqueDesMotsDePasse politique, Clock horloge) {
        this.etablissements = etablissements;
        this.comptes = comptes;
        this.politique = politique;
        this.horloge = horloge;
    }

    public record Ouverture(String identifiant, String nomAffichage, String motDePasseProvisoire) {
    }

    @Journalise(ActeJournalise.ADMINISTRER_UN_COMPTE)
    public ListerLesAdministrateursDUnEtablissement.VueAdministrateur executer(
            ContexteAutorisation contexte, @EtablissementVise String code, Ouverture ouverture) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        Etablissement etablissement = ouvert(code);
        // La politique est celle de l'établissement ouvert, non celle de l'exploitation.
        politique.exigerAcceptable(etablissement.identifiant(), ouverture.motDePasseProvisoire());
        String identifiant = ouverture.identifiant() == null ? ""
                : ouverture.identifiant().trim().toLowerCase();
        exigerLibre(identifiant);

        CompteUtilisateur compte = CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(
                identifiant, identifiant, etablissement.identifiant(), ouverture.nomAffichage(),
                EnumSet.of(Role.ROLE_TS_ADMINISTRATION),
                politique.empreinteAcceptable(etablissement.identifiant(), ouverture.motDePasseProvisoire()), true),
                horloge.instant());
        comptes.enregistrer(compte);
        return new ListerLesAdministrateursDUnEtablissement.VueAdministrateur(compte.identifiant(),
                compte.nomAffichage(), compte.estActif(), compte.motDePasseAChanger());
    }

    private Etablissement ouvert(String code) {
        Etablissement etablissement = etablissements.parIdentifiant(new IdentifiantEtablissement(code))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.identite.aucun-etablissement-inscrit-sous-code",
                        "Aucun établissement inscrit sous le code « {{code}} ».",
                        ParametreDeRefus.texte("code", String.valueOf(code))));
        if (!etablissement.actif() && etablissement.etat() != EtatDuTenant.EN_PREPARATION) {
            throw new RegleMetierViolee("refus.application.identite.etablissement-ni-actif-ni-preparation-reactivez-avant",
                    "L'établissement « {{code}} » n'est ni actif ni en préparation : réactivez-le avant d'y ouvrir un compte d'administration.",
                    ParametreDeRefus.texte("code", String.valueOf(code)));
        }
        return etablissement;
    }

    private void exigerLibre(String identifiant) {
        if (comptes.identifiantDeConnexionPris(identifiant)) {
            throw new RegleMetierViolee("refus.application.identite.identifiant-deja-pris-2",
                    "L'identifiant « {{identifiant}} » est déjà pris.",
                    ParametreDeRefus.texte("identifiant", String.valueOf(identifiant)));
        }
    }
}
