package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.application.journal.EtablissementVise;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.identite.CoffreDeSecrets;
import ca.vinaitsolution.telesoin.domain.identite.ConfigurationDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DepotConfigurationsDeFederation;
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
import java.util.Optional;

/**
 * L'exploitation déclare le fournisseur d'identités d'un établissement (devis 18.1, 18.2, 18.12;
 * ADR-0025).
 *
 * <p>Réservé au super-administrateur : la configuration décide qui peut entrer dans l'établissement,
 * et la confier à l'administration de l'établissement lui permettrait de se déclarer un fournisseur
 * de complaisance. L'acte est versé au journal de l'établissement visé.
 *
 * <p>Le secret n'est jamais saisi ni rendu : seule sa référence l'est, et la vue dit seulement s'il
 * est fourni au processus — ce qui suffit à diagnostiquer un déploiement incomplet.
 */
public class ConfigurerLaFederation {

    private final DepotConfigurationsDeFederation configurations;
    private final DepotEtablissements etablissements;
    private final CoffreDeSecrets coffre;
    private final Clock horloge;

    public ConfigurerLaFederation(DepotConfigurationsDeFederation configurations, DepotEtablissements etablissements,
                                  CoffreDeSecrets coffre, Clock horloge) {
        this.configurations = configurations;
        this.etablissements = etablissements;
        this.coffre = coffre;
        this.horloge = horloge;
    }

    /** Ce que l'exploitant saisit. */
    public record Reglage(String libelle, String emetteur, String identifiantClient, String referenceDuSecret,
                          String revendicationDIdentifiant, List<String> portees, String approbationDesAttributs,
                          boolean mfaExigeeDuFournisseur, boolean active) {
    }

    /** Ce que l'écran montre; {@code configure} faux tant que rien n'a été déclaré. */
    public record VueFederation(String etablissement, boolean configure, String libelle, String emetteur,
                                String identifiantClient, String referenceDuSecret, boolean secretDisponible,
                                String revendicationDIdentifiant, List<String> portees,
                                String approbationDesAttributs, boolean mfaExigeeDuFournisseur, boolean active,
                                String modifieePar, Instant modifieeA) {
    }

    public VueFederation consulter(ContexteAutorisation contexte, String code) {
        IdentifiantEtablissement etablissement = etablissementInscrit(contexte, code);
        return configurations.de(etablissement).map(this::vue).orElseGet(() -> new VueFederation(
                etablissement.code(), false, null, null, null, null, false, "preferred_username", List.of(), null,
                false, false, null, null));
    }

    @Journalise(ActeJournalise.ADMINISTRER_LA_FEDERATION)
    public VueFederation enregistrer(ContexteAutorisation contexte, @EtablissementVise String code, Reglage reglage) {
        IdentifiantEtablissement etablissement = etablissementInscrit(contexte, code);
        if (reglage == null) {
            throw new RegleMetierViolee("refus.application.identite.reglage-fournisseur-vide",
                    "Le réglage du fournisseur est vide.");
        }
        ConfigurationDeFederation configuration = new ConfigurationDeFederation(etablissement, reglage.libelle(),
                emetteur(reglage.emetteur()), reglage.identifiantClient(),
                new ReferenceDeSecret(Optional.ofNullable(reglage.referenceDuSecret()).orElse("")),
                reglage.revendicationDIdentifiant(), reglage.portees(), reglage.approbationDesAttributs(),
                reglage.mfaExigeeDuFournisseur(), reglage.active(), contexte.identifiantUtilisateur(),
                horloge.instant());
        configurations.enregistrer(configuration);
        return vue(configuration);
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

    private VueFederation vue(ConfigurationDeFederation configuration) {
        return new VueFederation(configuration.etablissement().code(), true, configuration.libelle(),
                configuration.emetteur().toString(), configuration.identifiantClient(),
                configuration.secret().valeur(), coffre.reveler(configuration.secret()).isPresent(),
                configuration.revendicationDIdentifiant(), configuration.portees(),
                configuration.approbationDesAttributs(), configuration.mfaExigeeDuFournisseur(),
                configuration.active(), configuration.modifieePar(), configuration.modifieeA());
    }
}
