package ca.vinaitsolution.telesoin.domain.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Fédération Entra ID : certificat, locataire, groupes proposant des rôles (ADR-0249)")
class FederationEntraDomaineTest {

    private static final IdentifiantEtablissement SQ_CN = new IdentifiantEtablissement("SQ-CN");
    private static final Instant MAINTENANT = Instant.parse("2026-12-13T14:00:00Z");
    private static final String TID = "72f988bf-86f1-41af-91ab-2d7cd011db47";
    private static final URI EMETTEUR = URI.create("https://login.microsoftonline.com/" + TID + "/v2.0");
    private static final SignatureDeVersion ADMINISTRATION = new SignatureDeVersion("adm.roy", MAINTENANT);
    private static final IdentifiantRole ROLE = new IdentifiantRole(UUID.fromString(
            "00000000-0000-0000-0000-000000000001"));
    private static final IdentifiantRole AUTRE_ROLE = new IdentifiantRole(UUID.fromString(
            "00000000-0000-0000-0000-000000000002"));

    private static ConfigurationDeFederation configuration(URI emetteur, MethodeDAuthentificationDuClient methode,
                                                           LocataireEntra locataire, boolean groupes,
                                                           String approbation) {
        return new ConfigurationDeFederation(SQ_CN, "Entra ID", emetteur, "telesoin",
                new ReferenceDeSecret("env:OIDC_SQ_CN_CERTIFICAT"), "preferred_username", List.of(), approbation,
                true, true, "exploitant", MAINTENANT, methode, locataire, groupes);
    }

    @Nested
    @DisplayName("locataire Entra ID")
    class Locataire {

        @Test
        @DisplayName("un GUID, ramené en minuscules; comparé au tid sans égard à la casse")
        void guid() {
            LocataireEntra locataire = new LocataireEntra(" " + TID.toUpperCase() + " ");
            assertThat(locataire.valeur()).isEqualTo(TID);
            assertThat(locataire.concordeAvec(TID.toUpperCase())).isTrue();
            assertThat(locataire.concordeAvec("00000000-0000-0000-0000-000000000000")).isFalse();
            assertThat(locataire.concordeAvec(null)).isFalse();
        }

        @Test
        @DisplayName("tout autre texte est refusé; un champ vide n'en déclare aucun")
        void refus() {
            for (String invalide : Arrays.asList(null, "", "common", TID + "x", "72f988bf86f141af91ab2d7cd011db47")) {
                assertThatThrownBy(() -> new LocataireEntra(invalide)).isInstanceOf(RegleMetierViolee.class)
                        .hasMessageContaining("GUID");
            }
            assertThat(LocataireEntra.ouAucun(null)).isNull();
            assertThat(LocataireEntra.ouAucun("  ")).isNull();
            assertThat(LocataireEntra.ouAucun(TID)).isEqualTo(new LocataireEntra(TID));
        }
    }

    @Nested
    @DisplayName("configuration du fournisseur")
    class Configuration {

        @Test
        @DisplayName("par certificat, locataire concordant, groupes approuvés")
        void parCertificat() {
            ConfigurationDeFederation configuration = configuration(EMETTEUR, MethodeDAuthentificationDuClient.CERTIFICAT,
                    new LocataireEntra(TID), true, "DEC-2026-12");
            assertThat(configuration.parCertificat()).isTrue();
            assertThat(configuration.lireLesGroupes()).isTrue();
            assertThat(configuration.locataire().valeur()).isEqualTo(TID);
        }

        @Test
        @DisplayName("sans méthode : secret partagé, comme avant ADR-0249")
        void parDefaut() {
            assertThat(configuration(EMETTEUR, null, null, false, null).methodeDuClient())
                    .isEqualTo(MethodeDAuthentificationDuClient.SECRET_PARTAGE);
            ConfigurationDeFederation ancienne = new ConfigurationDeFederation(SQ_CN, "Entra ID", EMETTEUR, "telesoin",
                    new ReferenceDeSecret("env:OIDC_SQ_CN"), "preferred_username", List.of(), null, false, true,
                    "exploitant", MAINTENANT);
            assertThat(ancienne.parCertificat()).isFalse();
            assertThat(ancienne.locataire()).isNull();
            assertThat(ancienne.lireLesGroupes()).isFalse();
        }

        @Test
        @DisplayName("lire les groupes exige l'approbation de l'organisme, comme une portée de plus")
        void groupesSansApprobation() {
            assertThatThrownBy(() -> configuration(EMETTEUR, null, null, true, " "))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("approbation");
        }

        @Test
        @DisplayName("un locataire qui n'est pas celui de l'émetteur est refusé")
        void locataireDiscordant() {
            assertThatThrownBy(() -> configuration(EMETTEUR, null,
                    new LocataireEntra("00000000-0000-0000-0000-000000000000"), false, null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("même Tenant ID");
        }

        @Test
        @DisplayName("un émetteur sans locataire dans son chemin admet le locataire déclaré (vérifié par tid)")
        void emetteurSansLocataire() {
            ConfigurationDeFederation configuration = configuration(URI.create("https://sts.exemple.quebec/realms/sq"),
                    null, new LocataireEntra(TID), false, null);
            assertThat(configuration.locataire()).isEqualTo(new LocataireEntra(TID));
        }
    }

    @Nested
    @DisplayName("identité attestée et liaison")
    class Attributs {

        private final SujetInstitutionnel sujet = new SujetInstitutionnel(EMETTEUR.toString(), "sujet-1");

        @Test
        @DisplayName("tid, oid et groupes : valeurs nettoyées, groupes dédoublonnés, hors forme écartés")
        void attributs() {
            IdentiteAttestee.AttributsDuLocataire attributs = new IdentiteAttestee.AttributsDuLocataire(" " + TID,
                    "x".repeat(65), Arrays.asList("g-1", "g-1", null, " ", "y".repeat(65), "g-2"));
            assertThat(attributs.locataire()).isEqualTo(TID);
            assertThat(attributs.objet()).isNull();
            assertThat(attributs.groupes()).containsExactly("g-1", "g-2");
            IdentiteAttestee.AttributsDuLocataire vides = new IdentiteAttestee.AttributsDuLocataire(null, " ", null);
            assertThat(vides).isEqualTo(IdentiteAttestee.AttributsDuLocataire.AUCUN);
        }

        @Test
        @DisplayName("sans attribut : aucun; une liaison sans attribut n'en garde aucun")
        void sansAttribut() {
            assertThat(new IdentiteAttestee("Inf.Tremblay", sujet, null, false).attributs())
                    .isEqualTo(IdentiteAttestee.AttributsDuLocataire.AUCUN);
            assertThat(new IdentiteAttestee("inf.tremblay", sujet, null, false, null).attributs())
                    .isEqualTo(IdentiteAttestee.AttributsDuLocataire.AUCUN);
            LiaisonInstitutionnelle liaison = new LiaisonInstitutionnelle(SQ_CN, sujet, "inf.tremblay", MAINTENANT);
            assertThat(liaison.locataire()).isNull();
            assertThat(liaison.objet()).isNull();
            assertThat(new LiaisonInstitutionnelle(SQ_CN, sujet, "inf.tremblay", MAINTENANT, TID, "oid-1").objet())
                    .isEqualTo("oid-1");
        }
    }

    @Nested
    @DisplayName("groupes proposant des rôles")
    class Correspondances {

        private CorrespondanceDeGroupe correspondance(String groupe, IdentifiantRole role) {
            return new CorrespondanceDeGroupe(UUID.randomUUID(), SQ_CN, groupe, " Infirmières SAD ", role,
                    ADMINISTRATION);
        }

        @Test
        @DisplayName("un groupe se désigne par l'identifiant du jeton; le libellé est facultatif et borné")
        void validation() {
            CorrespondanceDeGroupe valide = correspondance(" " + TID + " ", ROLE);
            assertThat(valide.groupe()).isEqualTo(TID);
            assertThat(valide.libelleDuGroupe()).isEqualTo("Infirmières SAD");
            assertThat(new CorrespondanceDeGroupe(UUID.randomUUID(), SQ_CN, "g", " ", ROLE, ADMINISTRATION)
                    .libelleDuGroupe()).isNull();
            assertThat(new CorrespondanceDeGroupe(UUID.randomUUID(), SQ_CN, "g", null, ROLE, ADMINISTRATION)
                    .libelleDuGroupe()).isNull();
            for (String invalide : Arrays.asList(null, "", "groupe avec espace", "g".repeat(65))) {
                assertThatThrownBy(() -> correspondance(invalide, ROLE)).isInstanceOf(RegleMetierViolee.class)
                        .hasMessageContaining("identifiant que porte le jeton");
            }
            assertThatThrownBy(() -> new CorrespondanceDeGroupe(UUID.randomUUID(), SQ_CN, "g", "n".repeat(121), ROLE,
                    ADMINISTRATION)).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("120");
        }

        @Test
        @DisplayName("une correspondance nomme son établissement, son rôle, son auteur et son identifiant")
        void incomplete() {
            UUID id = UUID.randomUUID();
            assertThatThrownBy(() -> new CorrespondanceDeGroupe(null, SQ_CN, "g", null, ROLE, ADMINISTRATION))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new CorrespondanceDeGroupe(id, null, "g", null, ROLE, ADMINISTRATION))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new CorrespondanceDeGroupe(id, SQ_CN, "g", null, null, ADMINISTRATION))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new CorrespondanceDeGroupe(id, SQ_CN, "g", null, ROLE, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("proposés : les rôles des groupes du jeton, une fois chacun, hors rôles déjà détenus")
        void proposes() {
            CorrespondancesDeGroupes enVigueur = new CorrespondancesDeGroupes(List.of(correspondance("g-1", ROLE),
                    correspondance("g-2", ROLE), correspondance("g-3", AUTRE_ROLE), correspondance("g-4", AUTRE_ROLE)));
            assertThat(enVigueur.proposes(List.of("g-2", "g-1", "g-9"), Set.of())).containsExactly(
                    java.util.Map.entry(ROLE, "g-1"));
            assertThat(enVigueur.proposes(List.of("g-1", "g-3"), Set.of(ROLE))).containsOnlyKeys(AUTRE_ROLE);
            assertThat(enVigueur.proposes(List.of(), Set.of())).isEmpty();
            assertThat(enVigueur.relieDeja("g-1", ROLE)).isTrue();
            assertThat(enVigueur.relieDeja("g-1", AUTRE_ROLE)).isFalse();
            assertThat(enVigueur.relieDeja("g-9", ROLE)).isFalse();
            assertThat(new CorrespondancesDeGroupes(null).enVigueur()).isEmpty();
        }
    }

    @Nested
    @DisplayName("proposition de rôle")
    class Proposition {

        private PropositionDeRole proposee() {
            return PropositionDeRole.proposer(UUID.randomUUID(), SQ_CN, "inf.tremblay", ROLE, "g-1", MAINTENANT);
        }

        @Test
        @DisplayName("en attente, puis décidée une seule fois, signée")
        void decider() {
            PropositionDeRole enAttente = proposee();
            assertThat(enAttente.estEnAttente()).isTrue();
            assertThat(enAttente.decisionPrise()).isEmpty();
            PropositionDeRole confirmee = enAttente.decider(DecisionSurProposition.CONFIRMEE, ADMINISTRATION);
            assertThat(confirmee.estEnAttente()).isFalse();
            assertThat(confirmee.decisionPrise()).contains(DecisionSurProposition.CONFIRMEE);
            assertThat(confirmee.decidee()).isEqualTo(ADMINISTRATION);
            assertThat(confirmee.identifiant()).isEqualTo(enAttente.identifiant());
            assertThatThrownBy(() -> confirmee.decider(DecisionSurProposition.REFUSEE, ADMINISTRATION))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà été décidée");
        }

        @Test
        @DisplayName("une proposition incomplète, ou une décision sans signature, est refusée")
        void incomplete() {
            UUID id = UUID.randomUUID();
            List<Runnable> invalides = List.of(
                    () -> PropositionDeRole.proposer(null, SQ_CN, "c", ROLE, "g", MAINTENANT),
                    () -> PropositionDeRole.proposer(id, null, "c", ROLE, "g", MAINTENANT),
                    () -> PropositionDeRole.proposer(id, SQ_CN, null, ROLE, "g", MAINTENANT),
                    () -> PropositionDeRole.proposer(id, SQ_CN, " ", ROLE, "g", MAINTENANT),
                    () -> PropositionDeRole.proposer(id, SQ_CN, "c", null, "g", MAINTENANT),
                    () -> PropositionDeRole.proposer(id, SQ_CN, "c", ROLE, null, MAINTENANT),
                    () -> PropositionDeRole.proposer(id, SQ_CN, "c", ROLE, " ", MAINTENANT),
                    () -> PropositionDeRole.proposer(id, SQ_CN, "c", ROLE, "g", null));
            invalides.forEach(invalide -> assertThatThrownBy(invalide::run).isInstanceOf(RegleMetierViolee.class));
            assertThatThrownBy(() -> new PropositionDeRole(id, SQ_CN, "c", ROLE, "g", MAINTENANT,
                    DecisionSurProposition.REFUSEE, null)).hasMessageContaining("signée");
            assertThatThrownBy(() -> new PropositionDeRole(id, SQ_CN, "c", ROLE, "g", MAINTENANT, null,
                    ADMINISTRATION)).hasMessageContaining("signée");
        }
    }

    @Nested
    @DisplayName("essai et certificat")
    class Essai {

        @Test
        @DisplayName("un essai réussit si chaque vérification réussit")
        void resultat() {
            EssaiDuFournisseur.Verification reussie = new EssaiDuFournisseur.Verification(
                    VerificationDuFournisseur.DECOUVERTE, true, EMETTEUR.toString());
            EssaiDuFournisseur.Verification echouee = new EssaiDuFournisseur.Verification(
                    VerificationDuFournisseur.CLEFS_PUBLIEES, false, "0");
            assertThat(new EssaiDuFournisseur.Resultat(List.of(reussie)).reussi()).isTrue();
            assertThat(new EssaiDuFournisseur.Resultat(List.of(reussie, echouee)).reussi()).isFalse();
        }

        @Test
        @DisplayName("un certificat est signalé dans les trente jours de son échéance, ou échu")
        void preavis() {
            assertThat(CertificatsDuClient.bientotEchu(MAINTENANT.plus(Duration.ofDays(31)), MAINTENANT)).isFalse();
            assertThat(CertificatsDuClient.bientotEchu(MAINTENANT.plus(CertificatsDuClient.PREAVIS), MAINTENANT))
                    .isTrue();
            assertThat(CertificatsDuClient.bientotEchu(MAINTENANT.minusSeconds(1), MAINTENANT)).isTrue();
        }
    }
}
