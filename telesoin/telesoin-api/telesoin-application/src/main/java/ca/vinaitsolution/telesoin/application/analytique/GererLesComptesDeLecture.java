package ca.vinaitsolution.telesoin.application.analytique;

import ca.vinaitsolution.telesoin.application.journal.EtablissementVise;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.journal.PrecisionAuJournal;
import ca.vinaitsolution.telesoin.domain.analytique.ActivationsAnalytiques;
import ca.vinaitsolution.telesoin.domain.analytique.CompteDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.GenerateurDeMotsDePasse;
import ca.vinaitsolution.telesoin.domain.analytique.MotDePasseDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.NomDeCompteDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.RegistreDesComptesDeLecture;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import java.time.Clock;
import java.util.Comparator;
import java.util.List;

/**
 * Les comptes PostgreSQL de lecture analytique, ouverts et révoqués par l'exploitation (critère 11.3, ADR-0098).
 *
 * <p>Un rôle de la base est un objet de la plateforme, non de l'établissement : seule l'exploitation l'ouvre, et
 * seulement pour un établissement qui a activé l'accès en lecture. Le mot de passe est généré, rendu une seule
 * fois — il n'est conservé nulle part, la base n'en reçoit que le vérificateur —, et l'acte est versé au journal de
 * l'établissement visé.
 */
public class GererLesComptesDeLecture {

    private final RegistreDesComptesDeLecture registre;
    private final DepotEtablissements etablissements;
    private final ActivationsAnalytiques activations;
    private final GenerateurDeMotsDePasse generateur;
    private final Clock horloge;

    public GererLesComptesDeLecture(RegistreDesComptesDeLecture registre, DepotEtablissements etablissements,
                                    ActivationsAnalytiques activations, GenerateurDeMotsDePasse generateur,
                                    Clock horloge) {
        this.registre = registre;
        this.etablissements = etablissements;
        this.activations = activations;
        this.generateur = generateur;
        this.horloge = horloge;
    }

    /** Ce que l'exploitation reçoit à l'ouverture : le compte, et son mot de passe, montré cette fois seulement. */
    public record CompteOuvert(CompteDeLecture compte, MotDePasseDeLecture motDePasse) implements PrecisionAuJournal {

        @Override
        public String precisionAuJournal() {
            return "Compte " + compte.nom();
        }
    }

    @Journalise(ActeJournalise.CONSULTER_LES_COMPTES_DE_LECTURE_ANALYTIQUE)
    public List<CompteDeLecture> lister(ContexteAutorisation contexte) {
        exigerExploitation(contexte);
        return registre.comptes().stream()
                .sorted(Comparator.comparing((CompteDeLecture compte) -> compte.etablissement().code())
                        .thenComparing(compte -> compte.nom().valeur()))
                .toList();
    }

    @Journalise(ActeJournalise.OUVRIR_UN_COMPTE_DE_LECTURE_ANALYTIQUE)
    public CompteOuvert ouvrir(ContexteAutorisation contexte, @EtablissementVise String code, String usage) {
        exigerExploitation(contexte);
        IdentifiantEtablissement etablissement = inscrit(code);
        activations.de(etablissement).exigerLAccesEnLecture();
        NomDeCompteDeLecture nom = NomDeCompteDeLecture.pour(etablissement, usage);
        if (registre.nomPris(nom)) {
            throw new RegleMetierViolee("refus.application.analytique.compte-existe-deja-nommez-autre-usage",
                    "Le compte « {{nom}} » existe déjà : nommez un autre usage.",
                    ParametreDeRefus.texte("nom", String.valueOf(nom)));
        }
        CompteDeLecture compte = CompteDeLecture.accorde(nom, etablissement, contexte.identifiantUtilisateur(),
                horloge.instant());
        MotDePasseDeLecture motDePasse = generateur.generer();
        registre.ouvrir(compte, motDePasse);
        return new CompteOuvert(compte, motDePasse);
    }

    @Journalise(ActeJournalise.REVOQUER_UN_COMPTE_DE_LECTURE_ANALYTIQUE)
    public CompteDeLecture revoquer(ContexteAutorisation contexte, @EtablissementVise String code, String nom) {
        exigerExploitation(contexte);
        IdentifiantEtablissement etablissement = inscrit(code);
        NomDeCompteDeLecture compte = new NomDeCompteDeLecture(nom);
        CompteDeLecture courant = registre.compte(compte).filter(trouve -> trouve.etablissement().equals(etablissement))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.analytique.aucun-compte-lecture",
                        "Aucun compte de lecture « {{nom}} » pour « {{code}} ».",
                        ParametreDeRefus.texte("nom", String.valueOf(nom)),
                        ParametreDeRefus.texte("code", String.valueOf(code))));
        if (!courant.estActif()) {
            throw new RegleMetierViolee("refus.application.analytique.compte-deja-revoque",
                    "Le compte « {{nom}} » est déjà révoqué.",
                    ParametreDeRefus.texte("nom", String.valueOf(nom)));
        }
        registre.revoquer(compte, contexte.identifiantUtilisateur(), horloge.instant());
        return registre.compte(compte).orElseThrow();
    }

    /*
     * Le super-administrateur n'a pas de permission d'établissement : sa vérification reste par rôle codé, comme
     * pour les modules de l'établissement (cliquet de PermissionsDesModelesTest).
     */
    private static void exigerExploitation(ContexteAutorisation contexte) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
    }

    private IdentifiantEtablissement inscrit(String code) {
        IdentifiantEtablissement etablissement = new IdentifiantEtablissement(code);
        if (etablissements.parIdentifiant(etablissement).isEmpty()) {
            throw new RessourceIntrouvable("refus.application.analytique.aucun-etablissement-inscrit-sous-code",
                    "Aucun établissement inscrit sous le code « {{code}} ».",
                    ParametreDeRefus.texte("code", String.valueOf(code)));
        }
        return etablissement;
    }
}
