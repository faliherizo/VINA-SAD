package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.application.journal.EtablissementVise;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.identite.CertificatsDuClient;
import ca.vinaitsolution.telesoin.domain.identite.CoffreDeSecrets;
import ca.vinaitsolution.telesoin.domain.identite.ConfigurationDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DepotConfigurationsDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.EssaiDuFournisseur;
import ca.vinaitsolution.telesoin.domain.identite.LocataireEntra;
import ca.vinaitsolution.telesoin.domain.identite.MethodeDAuthentificationDuClient;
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
 * est fourni au processus — ce qui suffit à diagnostiquer un déploiement incomplet. Pour un certificat
 * ({@code private_key_jwt}), elle dit aussi son échéance, et la signale un mois à l'avance (ADR-0249).
 */
public class ConfigurerLaFederation {

    private final DepotConfigurationsDeFederation configurations;
    private final DepotEtablissements etablissements;
    private final Verifications verifications;
    private final Clock horloge;

    /** Ce qui éprouve un fournisseur sans le modifier : son secret, son certificat, sa découverte. */
    public record Verifications(CoffreDeSecrets coffre, CertificatsDuClient certificats, EssaiDuFournisseur essai) {
    }

    public ConfigurerLaFederation(DepotConfigurationsDeFederation configurations, DepotEtablissements etablissements,
                                  Verifications verifications, Clock horloge) {
        this.configurations = configurations;
        this.etablissements = etablissements;
        this.verifications = verifications;
        this.horloge = horloge;
    }

    /**
     * Ce que l'exploitant saisit.
     *
     * @param methodeDuClient {@code SECRET_PARTAGE} (défaut) ou {@code CERTIFICAT}
     * @param locataire       Tenant ID Entra ID attendu dans {@code tid}, ou vide
     */
    public record Reglage(String libelle, String emetteur, String identifiantClient, String referenceDuSecret,
                          String revendicationDIdentifiant, List<String> portees, String approbationDesAttributs,
                          boolean mfaExigeeDuFournisseur, boolean active, String methodeDuClient, String locataire,
                          boolean lireLesGroupes) {

        /** Secret partagé, sans locataire ni groupes. */
        public Reglage(String libelle, String emetteur, String identifiantClient, String referenceDuSecret,
                       String revendicationDIdentifiant, List<String> portees, String approbationDesAttributs,
                       boolean mfaExigeeDuFournisseur, boolean active) {
            this(libelle, emetteur, identifiantClient, referenceDuSecret, revendicationDIdentifiant, portees,
                    approbationDesAttributs, mfaExigeeDuFournisseur, active, null, null, false);
        }
    }

    /** Ce que l'écran montre; {@code configure} faux tant que rien n'a été déclaré. */
    public record VueFederation(String etablissement, boolean configure, String libelle, String emetteur,
                                String identifiantClient, String referenceDuSecret, boolean secretDisponible,
                                String revendicationDIdentifiant, List<String> portees,
                                String approbationDesAttributs, boolean mfaExigeeDuFournisseur, boolean active,
                                String modifieePar, Instant modifieeA, String methodeDuClient, String locataire,
                                boolean lireLesGroupes, Instant certificatExpireLe, boolean certificatBientotEchu) {
    }

    /** Une vérification de l'essai, et son issue; le détail est une donnée brute, jamais un texte. */
    public record VueVerification(String code, boolean reussie, String detail) {
    }

    /** L'issue d'un essai de connexion du fournisseur. */
    public record VueEssai(String etablissement, boolean reussi, List<VueVerification> verifications) {
    }

    public VueFederation consulter(ContexteAutorisation contexte, String code) {
        IdentifiantEtablissement etablissement = etablissementInscrit(contexte, code);
        return configurations.de(etablissement).map(this::vue).orElseGet(() -> new VueFederation(
                etablissement.code(), false, null, null, null, null, false, "preferred_username", List.of(), null,
                false, false, null, null, MethodeDAuthentificationDuClient.SECRET_PARTAGE.name(), null, false, null,
                false));
    }

    /**
     * Essaie le fournisseur déclaré, sans personne devant l'écran : découverte, clefs, locataire, secret ou
     * certificat. Lecture seule : rien n'est modifié, donc rien n'est journalisé.
     */
    public VueEssai essayer(ContexteAutorisation contexte, String code) {
        IdentifiantEtablissement etablissement = etablissementInscrit(contexte, code);
        ConfigurationDeFederation configuration = configurations.de(etablissement)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.identite.aucun-fournisseur-a-essayer",
                        "Aucun fournisseur d'identités n'est déclaré pour cet établissement : enregistrez-le avant de "
                        + "l'essayer."));
        EssaiDuFournisseur.Resultat resultat = verifications.essai().essayer(configuration);
        return new VueEssai(etablissement.code(), resultat.reussi(), resultat.verifications().stream()
                .map(verification -> new VueVerification(verification.code().name(), verification.reussie(),
                        verification.detail()))
                .toList());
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
                horloge.instant(), methode(reglage.methodeDuClient()), LocataireEntra.ouAucun(reglage.locataire()),
                reglage.lireLesGroupes());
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

    private static MethodeDAuthentificationDuClient methode(String saisie) {
        if (saisie == null || saisie.isBlank()) {
            return MethodeDAuthentificationDuClient.SECRET_PARTAGE;
        }
        try {
            return MethodeDAuthentificationDuClient.valueOf(saisie.strip());
        } catch (IllegalArgumentException inconnue) {
            throw new RegleMetierViolee("refus.application.identite.methode-du-client-inconnue",
                    "L'authentification du client est « SECRET_PARTAGE » ou « CERTIFICAT ».");
        }
    }

    private VueFederation vue(ConfigurationDeFederation configuration) {
        Instant echeance = configuration.parCertificat()
                ? verifications.certificats().echeance(configuration.secret()).orElse(null) : null;
        boolean bientotEchu = echeance != null && CertificatsDuClient.bientotEchu(echeance, horloge.instant());
        return new VueFederation(configuration.etablissement().code(), true, configuration.libelle(),
                configuration.emetteur().toString(), configuration.identifiantClient(),
                configuration.secret().valeur(), verifications.coffre().reveler(configuration.secret()).isPresent(),
                configuration.revendicationDIdentifiant(), configuration.portees(),
                configuration.approbationDesAttributs(), configuration.mfaExigeeDuFournisseur(),
                configuration.active(), configuration.modifieePar(), configuration.modifieeA(),
                configuration.methodeDuClient().name(),
                configuration.locataire() == null ? null : configuration.locataire().valeur(),
                configuration.lireLesGroupes(), echeance, bientotEchu);
    }
}
