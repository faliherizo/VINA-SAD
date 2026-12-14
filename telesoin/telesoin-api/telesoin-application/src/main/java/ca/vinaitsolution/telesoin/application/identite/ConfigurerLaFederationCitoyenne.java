package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.application.journal.EtablissementVise;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.identite.CoffreDeSecrets;
import ca.vinaitsolution.telesoin.domain.identite.DepotFederationsCitoyennes;
import ca.vinaitsolution.telesoin.domain.identite.EchelleDeGarantie;
import ca.vinaitsolution.telesoin.domain.identite.FederationCitoyenne;
import ca.vinaitsolution.telesoin.domain.identite.ReferenceDeSecret;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.util.List;

/**
 * L'exploitation déclare le fournisseur d'identité citoyenne d'un établissement (US-649, ADR-0264) : le SQIN quand
 * l'entente sera conclue (⛔), la doublure « citoyen » en démonstration. Désactivé tant que rien n'est déclaré.
 *
 * <p>Réservé au super-administrateur, comme le fournisseur du personnel : la configuration décide qui peut ouvrir un
 * dossier de santé. L'acte est versé au journal de l'établissement visé. Le secret n'est jamais saisi ni rendu : seule
 * sa référence l'est, et la vue dit seulement s'il est fourni au processus.
 */
public class ConfigurerLaFederationCitoyenne {

    private final DepotFederationsCitoyennes federations;
    private final DepotEtablissements etablissements;
    private final CoffreDeSecrets coffre;
    private final Clock horloge;

    public ConfigurerLaFederationCitoyenne(DepotFederationsCitoyennes federations, DepotEtablissements etablissements,
                                           CoffreDeSecrets coffre, Clock horloge) {
        this.federations = federations;
        this.etablissements = etablissements;
        this.coffre = coffre;
        this.horloge = horloge;
    }

    /**
     * Ce que l'exploitant saisit.
     *
     * @param niveauxDeGarantie les valeurs d'{@code acr} attestables, du plus faible au plus élevé
     * @param garantieMinimale  le niveau qui tient lieu du second facteur, et sans lequel aucune liaison ne s'établit
     */
    public record Reglage(String libelle, String emetteur, String identifiantClient, String referenceDuSecret,
                          List<String> portees, String approbationDesAttributs, List<String> niveauxDeGarantie,
                          String garantieMinimale, boolean active) {
    }

    /** Ce que l'écran montre; {@code configure} faux tant que rien n'a été déclaré. */
    public record VueFederationCitoyenne(String etablissement, boolean configure, String libelle, String emetteur,
                                         String identifiantClient, String referenceDuSecret, boolean secretDisponible,
                                         List<String> portees, String approbationDesAttributs,
                                         List<String> niveauxDeGarantie, String garantieMinimale, boolean active,
                                         String modifieePar, Instant modifieeA) {
    }

    public VueFederationCitoyenne consulter(ContexteAutorisation contexte, String code) {
        IdentifiantEtablissement etablissement = etablissementInscrit(contexte, code);
        return federations.de(etablissement).map(this::vue).orElseGet(() -> new VueFederationCitoyenne(
                etablissement.code(), false, null, null, null, null, false, List.of(), null, List.of(), null, false,
                null, null));
    }

    @Journalise(ActeJournalise.ADMINISTRER_LA_FEDERATION)
    public VueFederationCitoyenne enregistrer(ContexteAutorisation contexte, @EtablissementVise String code,
                                              Reglage reglage) {
        IdentifiantEtablissement etablissement = etablissementInscrit(contexte, code);
        if (reglage == null) {
            throw new RegleMetierViolee("refus.application.identite.reglage-fournisseur-vide",
                    "Le réglage du fournisseur est vide.");
        }
        FederationCitoyenne federation = FederationCitoyenne.declarer(new FederationCitoyenne.Declaration(
                        etablissement, reglage.libelle(), emetteur(reglage.emetteur()), reglage.identifiantClient(),
                        new ReferenceDeSecret(reglage.referenceDuSecret() == null ? "" : reglage.referenceDuSecret()),
                        reglage.portees(), reglage.approbationDesAttributs(), reglage.active()),
                new EchelleDeGarantie(reglage.niveauxDeGarantie()), reglage.garantieMinimale(),
                contexte.identifiantUtilisateur(), horloge.instant());
        federations.enregistrer(federation);
        return vue(federation);
    }

    private IdentifiantEtablissement etablissementInscrit(ContexteAutorisation contexte, String code) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        IdentifiantEtablissement etablissement = new IdentifiantEtablissement(code);
        if (etablissements.parIdentifiant(etablissement).isEmpty()) {
            throw new RessourceIntrouvable("refus.application.identite.aucun-etablissement-inscrit-sous-code",
                    "Aucun établissement inscrit sous le code « {{code}} ».",
                    ParametreDeRefus.texte("code", String.valueOf(code)));
        }
        return etablissement;
    }

    private static URI emetteur(String saisi) {
        try {
            return URI.create(saisi == null ? "" : saisi.strip());
        } catch (IllegalArgumentException malFormee) {
            throw new RegleMetierViolee("refus.application.identite.emetteur-adresse-valide",
                    "L'émetteur n'est pas une adresse valide.");
        }
    }

    private VueFederationCitoyenne vue(FederationCitoyenne federation) {
        var fournisseur = federation.fournisseur();
        return new VueFederationCitoyenne(federation.etablissement().code(), true, fournisseur.libelle(),
                fournisseur.emetteur().toString(), fournisseur.identifiantClient(), fournisseur.secret().valeur(),
                coffre.reveler(fournisseur.secret()).isPresent(), fournisseur.portees(),
                fournisseur.approbationDesAttributs(), federation.echelle().niveaux(), federation.garantieMinimale(),
                federation.active(), fournisseur.modifieePar(), fournisseur.modifieeA());
    }
}
