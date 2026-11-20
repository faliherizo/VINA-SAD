package ca.vinaitsolution.telesoin.domain.signature;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("Devis 4.8 — signature, cosignature et approbation des documents cliniques (ADR-0041)")
class SignatureDesDocumentsTest {

    static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    static final IdentifiantEtablissement AILLEURS = new IdentifiantEtablissement("AILLEURS");
    static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.fromString("00000000-0000-0000-0000-000000000001"));
    static final TypeDeDocument PLAN = new TypeDeDocument("version-de-plan");
    static final Instant LE = Instant.parse("2026-11-19T15:00:00Z");
    static final LocalDate AUJOURD_HUI = LocalDate.of(2026, 11, 19);
    static final Intervenant.Role INTERVENANT = new Intervenant.Role("INTERVENANT", "Intervenant");
    static final Intervenant.Role SUPERVISION = new Intervenant.Role("SUPERVISION", "Supervision clinique");
    static final Intervenant.Role PILOTAGE = new Intervenant.Role("PILOTAGE", "Pilotage clinique");
    static final Intervenant AUTEUR = new Intervenant("inf.tremblay", "Julie Tremblay", List.of(INTERVENANT),
            Optional.of("Infirmière"));
    static final Intervenant SUPERVISEUR = new Intervenant("sup.roy", "Marc Roy", List.of(INTERVENANT, SUPERVISION),
            Optional.empty());
    static final Intervenant CHEFFE = new Intervenant("chef.cote", "Ève Côté", List.of(PILOTAGE), Optional.empty());

    static DocumentSignable document(String contenu) {
        return new DocumentSignable(new DocumentSignable.Reference(PLAN, "plan-1-v1"), ICI, USAGER, "inf.tremblay",
                "PTI — v1", contenu);
    }

    static DossierDeSignature.RegleAppliquee regle(String cosignataire, String approbateur) {
        return new DossierDeSignature.RegleAppliquee(2, new ExigencesDeSignature(true,
                Optional.ofNullable(cosignataire), Optional.ofNullable(approbateur)));
    }

    static DossierDeSignature signe(DossierDeSignature.RegleAppliquee regle) {
        return DossierDeSignature.signer(UUID.randomUUID(), document("contenu"), regle, AUTEUR, LE, UUID.randomUUID());
    }

    static EmpreinteDuContenu meme() {
        return EmpreinteDuContenu.de("contenu");
    }

    @Nested
    @DisplayName("le document et son empreinte")
    class LeDocument {

        @Test
        @DisplayName("l'empreinte est le SHA-256 du contenu en UTF-8, stable d'une lecture à l'autre")
        void empreinte() {
            assertThat(EmpreinteDuContenu.de("abc").hex())
                    .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
            assertThat(document("x").empreinte()).isEqualTo(document("x").empreinte())
                    .isNotEqualTo(document("y").empreinte());
        }

        @Test
        @DisplayName("une empreinte mal formée, un contenu vide ou un algorithme absent sont refusés")
        void empreinteInvalide() {
            assertThatThrownBy(() -> new EmpreinteDuContenu(null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EmpreinteDuContenu("ABC")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> EmpreinteDuContenu.de(null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> EmpreinteDuContenu.de("  ")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> EmpreinteDuContenu.condenser("SHA-INEXISTANT", "x"))
                    .isInstanceOf(IllegalStateException.class).hasMessageContaining("SHA-INEXISTANT");
        }

        @Test
        @DisplayName("la forme canonique : nature d'abord, une ligne par champ, valeurs absentes vides, échappées")
        void formeCanonique() {
            String texte = FormeCanonique.de(PLAN).ligne("titre", "a\nb\\c\rd").ligne("vide", (Object) null)
                    .ligne("facultatif", Optional.empty()).ligne("present", Optional.of(3)).texte();
            assertThat(texte).isEqualTo("nature=version-de-plan\ntitre=a\\nb\\\\c\\rd\nvide=\nfacultatif=\npresent=3\n");
        }

        @ParameterizedTest
        @ValueSource(strings = {"", "A", "Plan", "x", "1abc", "un_type"})
        @DisplayName("un type de document est un code en minuscules, chiffres et tirets")
        void typeInvalide(String code) {
            assertThatThrownBy(() -> new TypeDeDocument(code)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        void typeNul() {
            assertThatThrownBy(() -> new TypeDeDocument(null)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("la référence exige un identifiant de 1 à 80 caractères")
        void reference() {
            assertThatThrownBy(() -> new DocumentSignable.Reference(PLAN, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DocumentSignable.Reference(PLAN, " ")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DocumentSignable.Reference(PLAN, "x".repeat(81)))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThat(new DocumentSignable.Reference(PLAN, "x".repeat(80)).identifiant()).hasSize(80);
        }

        @Test
        @DisplayName("un document porte établissement, usager et auteur; son titre retombe sur l'identifiant")
        void documentValide() {
            DocumentSignable.Reference reference = new DocumentSignable.Reference(PLAN, "d");
            assertThatThrownBy(() -> new DocumentSignable(reference, null, USAGER, "a", "t", "c"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DocumentSignable(reference, ICI, null, "a", "t", "c"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DocumentSignable(reference, ICI, USAGER, null, "t", "c"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DocumentSignable(reference, ICI, USAGER, " ", "t", "c"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThat(new DocumentSignable(reference, ICI, USAGER, "a", null, "c").titre()).isEqualTo("d");
            assertThat(new DocumentSignable(reference, ICI, USAGER, "a", " ", "c").titre()).isEqualTo("d");
            assertThat(new DocumentSignable(reference, ICI, USAGER, "a", " Titre ", "c").titre()).isEqualTo("Titre");
            assertThat(new DocumentSignable(reference, ICI, USAGER, "a", "t".repeat(400), "c").titre()).hasSize(300);
        }
    }

    @Nested
    @DisplayName("les règles configurées")
    class LesRegles {

        RegleDeSignature version(int rang, LocalDate le, ExigencesDeSignature exigences) {
            return new RegleDeSignature(UUID.randomUUID(), ICI, PLAN, rang, le, exigences,
                    new RegleDeSignature.Publication("admin", LE, "motif"));
        }

        @Test
        @DisplayName("cosignature et approbation exigent la signature; les codes de rôle sont validés")
        void exigences() {
            assertThatThrownBy(() -> new ExigencesDeSignature(false, Optional.of("SUPERVISION"), Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ExigencesDeSignature(false, Optional.empty(), Optional.of("PILOTAGE")))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ExigencesDeSignature(true, Optional.of("superviseur"), Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("superviseur");
            ExigencesDeSignature exigences = new ExigencesDeSignature(true, Optional.of(" SUPERVISION "),
                    Optional.of(""));
            assertThat(exigences.roleCosignataire()).contains("SUPERVISION");
            assertThat(exigences.roleApprobateur()).isEmpty();
            assertThat(new ExigencesDeSignature(false, null, null)).isEqualTo(ExigencesDeSignature.AUCUNE);
            assertThat(exigences.roleExigePour(Etape.SIGNATURE)).isEmpty();
            assertThat(exigences.roleExigePour(Etape.COSIGNATURE)).contains("SUPERVISION");
            assertThat(exigences.roleExigePour(Etape.APPROBATION)).isEmpty();
        }

        @Test
        @DisplayName("une version porte son rang, sa date, son auteur et son motif")
        void versionValide() {
            ExigencesDeSignature aucune = ExigencesDeSignature.AUCUNE;
            assertThatThrownBy(() -> version(0, AUJOURD_HUI, aucune)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> version(1, null, aucune)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RegleDeSignature.Publication(null, LE, "m"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RegleDeSignature.Publication(" ", LE, "m"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RegleDeSignature.Publication("a", null, "m"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RegleDeSignature.Publication("a", LE, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RegleDeSignature.Publication("a", LE, " "))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RegleDeSignature.Publication("a", LE, "m".repeat(501)))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThat(new RegleDeSignature.Publication("a", LE, " Motif ").motif()).isEqualTo("Motif");
        }

        @Test
        @DisplayName("en vigueur : la plus récente date sans dépasser le jour; à date égale, la dernière publiée")
        void enVigueur() {
            ExigencesDeSignature simple = new ExigencesDeSignature(true, Optional.empty(), Optional.empty());
            ExigencesDeSignature cosignee = new ExigencesDeSignature(true, Optional.of("SUPERVISION"), Optional.empty());
            ReglesDeSignature regles = ReglesDeSignature.de(ICI, PLAN, List.of(
                    version(3, AUJOURD_HUI.plusDays(10), simple), version(1, AUJOURD_HUI, simple),
                    version(2, AUJOURD_HUI, cosignee)));

            assertThat(regles.versions()).extracting(RegleDeSignature::version).containsExactly(1, 2, 3);
            assertThat(regles.enVigueurLe(AUJOURD_HUI.minusDays(1))).isEmpty();
            assertThat(regles.exigencesLe(AUJOURD_HUI.minusDays(1))).isEqualTo(ExigencesDeSignature.AUCUNE);
            assertThat(regles.enVigueurLe(AUJOURD_HUI)).map(RegleDeSignature::version).contains(2);
            assertThat(regles.exigencesLe(AUJOURD_HUI.plusDays(9))).isEqualTo(cosignee);
            assertThat(regles.enVigueurLe(AUJOURD_HUI.plusDays(10))).map(RegleDeSignature::version).contains(3);
            assertThat(ReglesDeSignature.de(ICI, PLAN, null).versions()).isEmpty();
        }

        @Test
        @DisplayName("une publication prend le rang suivant et ne s'applique jamais avant aujourd'hui")
        void publier() {
            ReglesDeSignature regles = ReglesDeSignature.de(ICI, PLAN, List.of(version(1, AUJOURD_HUI,
                    ExigencesDeSignature.AUCUNE)));
            RegleDeSignature.Publication publication = new RegleDeSignature.Publication("admin", LE, "Stage");

            RegleDeSignature publiee = regles.publier(UUID.randomUUID(), AUJOURD_HUI, ExigencesDeSignature.AUCUNE,
                    publication, AUJOURD_HUI);
            assertThat(publiee.version()).isEqualTo(2);
            assertThat(publiee.etablissement()).isEqualTo(ICI);
            assertThat(publiee.type()).isEqualTo(PLAN);
            assertThatThrownBy(() -> regles.publier(UUID.randomUUID(), AUJOURD_HUI.minusDays(1),
                    ExigencesDeSignature.AUCUNE, publication, AUJOURD_HUI))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("rétroactivement");
            assertThatThrownBy(() -> regles.publier(UUID.randomUUID(), null, ExigencesDeSignature.AUCUNE, publication,
                    AUJOURD_HUI)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("les versions d'une règle partagent leur type et leur établissement")
        void versionsHomogenes() {
            RegleDeSignature autreType = new RegleDeSignature(UUID.randomUUID(), ICI, new TypeDeDocument("fiche"), 1,
                    AUJOURD_HUI, ExigencesDeSignature.AUCUNE, new RegleDeSignature.Publication("a", LE, "m"));
            RegleDeSignature autreLieu = new RegleDeSignature(UUID.randomUUID(), AILLEURS, PLAN, 1, AUJOURD_HUI,
                    ExigencesDeSignature.AUCUNE, new RegleDeSignature.Publication("a", LE, "m"));
            assertThatThrownBy(() -> ReglesDeSignature.de(ICI, PLAN, List.of(autreType)))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> ReglesDeSignature.de(ICI, PLAN, List.of(autreLieu)))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("la signature de l'auteur")
    class LaSignature {

        @Test
        @DisplayName("fige le contenu par son empreinte et la règle du jour; l'auteur signe sous tous ses rôles")
        void figeLeContenu() {
            Intervenant auteur = new Intervenant("inf.tremblay", "Julie Tremblay", List.of(INTERVENANT, PILOTAGE),
                    Optional.of("Infirmière"));
            DossierDeSignature dossier = DossierDeSignature.signer(UUID.randomUUID(), document("contenu"),
                    regle("SUPERVISION", null), auteur, LE, UUID.randomUUID());

            assertThat(dossier.document().empreinte()).isEqualTo(meme());
            assertThat(dossier.document().titre()).isEqualTo("PTI — v1");
            assertThat(dossier.regle().version()).isEqualTo(2);
            assertThat(dossier.actes()).singleElement().satisfies(acte -> {
                assertThat(acte.etape()).isEqualTo(Etape.SIGNATURE);
                assertThat(acte.estAccordee()).isTrue();
                assertThat(acte.le()).isEqualTo(LE);
                assertThat(acte.signataire().nom()).isEqualTo("Julie Tremblay");
                assertThat(acte.signataire().qualite())
                        .isEqualTo(new Intervenant.Role("INTERVENANT,PILOTAGE", "Intervenant, Pilotage clinique"));
                assertThat(acte.signataire().profession()).contains("Infirmière");
            });
            assertThat(dossier.dernierActe()).isEqualTo(dossier.actes().get(0));
            assertThat(dossier.etat()).isEqualTo(EtatDeSignature.EN_ATTENTE_DE_COSIGNATURE);
            assertThat(dossier.etat().estSigne()).isTrue();
            assertThat(dossier.estIntegre(meme())).isTrue();
            assertThat(dossier.estIntegre(EmpreinteDuContenu.de("autre"))).isFalse();
        }

        @Test
        @DisplayName("seul l'auteur signe, et sous un rôle de l'établissement")
        void seulLAuteur() {
            assertThatThrownBy(() -> DossierDeSignature.signer(UUID.randomUUID(), document("c"), regle(null, null),
                    SUPERVISEUR, LE, UUID.randomUUID())).isInstanceOf(AccesRefuse.class);
            Intervenant sansRole = new Intervenant("inf.tremblay", null, null, null);
            assertThat(sansRole.nom()).isEqualTo("inf.tremblay");
            assertThat(sansRole.profession()).isEmpty();
            assertThatThrownBy(() -> DossierDeSignature.signer(UUID.randomUUID(), document("c"), regle(null, null),
                    sansRole, LE, UUID.randomUUID())).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("sans autre exigence, le document est signé dès la signature de l'auteur")
        void signatureSimple() {
            DossierDeSignature dossier = signe(DossierDeSignature.RegleAppliquee.de(Optional.empty()));
            assertThat(dossier.regle().version()).isZero();
            assertThat(dossier.etat()).isEqualTo(EtatDeSignature.SIGNE);
            assertThat(dossier.etapeAttendue()).isEmpty();
            assertThat(dossier.roleAttendu()).isEmpty();
            assertThat(dossier.etapeOuverteA(SUPERVISEUR)).isEmpty();
            assertThatThrownBy(() -> dossier.cosigner(SUPERVISEUR, meme(), LE, UUID.randomUUID()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("aucune cosignature");
        }

        @Test
        @DisplayName("l'état d'avant la signature dépend de la règle")
        void avantSignature() {
            assertThat(EtatDeSignature.avantSignature(ExigencesDeSignature.AUCUNE)).isEqualTo(EtatDeSignature.NON_SIGNE);
            assertThat(EtatDeSignature.avantSignature(new ExigencesDeSignature(true, Optional.empty(), Optional.empty())))
                    .isEqualTo(EtatDeSignature.A_SIGNER);
            assertThat(EtatDeSignature.NON_SIGNE.estSigne()).isFalse();
            assertThat(EtatDeSignature.A_SIGNER.estSigne()).isFalse();
            assertThat(EtatDeSignature.REFUSE.estSigne()).isTrue();
        }

        @Test
        @DisplayName("la règle appliquée vient de la version en vigueur; son rang n'est jamais négatif")
        void regleAppliquee() {
            RegleDeSignature enVigueur = new RegleDeSignature(UUID.randomUUID(), ICI, PLAN, 4, AUJOURD_HUI,
                    ExigencesDeSignature.AUCUNE, new RegleDeSignature.Publication("a", LE, "m"));
            assertThat(DossierDeSignature.RegleAppliquee.de(Optional.of(enVigueur)).version()).isEqualTo(4);
            assertThatThrownBy(() -> new DossierDeSignature.RegleAppliquee(-1, ExigencesDeSignature.AUCUNE))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("cosignature et approbation")
    class LaSuite {

        @Test
        @DisplayName("cosignée puis approuvée par d'autres personnes du rôle exigé : signée")
        void circuitComplet() {
            DossierDeSignature signe = signe(regle("SUPERVISION", "PILOTAGE"));
            assertThat(signe.etapeOuverteA(SUPERVISEUR)).contains(Etape.COSIGNATURE);
            assertThat(signe.etapeOuverteA(CHEFFE)).isEmpty();
            assertThat(signe.etapeOuverteA(AUTEUR)).isEmpty();
            assertThat(signe.roleAttendu()).contains("SUPERVISION");

            DossierDeSignature cosigne = signe.cosigner(SUPERVISEUR, meme(), LE, UUID.randomUUID());
            assertThat(cosigne.dernierActe().signataire().qualite()).isEqualTo(SUPERVISION);
            assertThat(cosigne.etat()).isEqualTo(EtatDeSignature.EN_ATTENTE_D_APPROBATION);
            assertThat(cosigne.etapeOuverteA(CHEFFE)).contains(Etape.APPROBATION);
            assertThat(signe.actes()).hasSize(1);

            DossierDeSignature approuve = cosigne.approuver(CHEFFE, meme(), LE, UUID.randomUUID());
            assertThat(approuve.etat()).isEqualTo(EtatDeSignature.SIGNE);
            assertThat(approuve.actes()).extracting(ActeDeSignature::etape)
                    .containsExactly(Etape.SIGNATURE, Etape.COSIGNATURE, Etape.APPROBATION);
        }

        @Test
        @DisplayName("approbation seule : attendue dès la signature")
        void approbationSeule() {
            DossierDeSignature signe = signe(regle(null, "PILOTAGE"));
            assertThat(signe.etat()).isEqualTo(EtatDeSignature.EN_ATTENTE_D_APPROBATION);
            assertThat(signe.approuver(CHEFFE, meme(), LE, UUID.randomUUID()).etat()).isEqualTo(EtatDeSignature.SIGNE);
            assertThatThrownBy(() -> signe.cosigner(SUPERVISEUR, meme(), LE, UUID.randomUUID()))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("l'approbation attend la cosignature")
        void ordre() {
            assertThatThrownBy(() -> signe(regle("SUPERVISION", "PILOTAGE")).approuver(CHEFFE, meme(), LE,
                    UUID.randomUUID())).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("cosignature");
        }

        @Test
        @DisplayName("ni l'auteur, ni une personne sans le rôle exigé")
        void qualite() {
            DossierDeSignature signe = signe(regle("SUPERVISION", null));
            assertThatThrownBy(() -> signe.cosigner(AUTEUR, meme(), LE, UUID.randomUUID()))
                    .isInstanceOf(AccesRefuse.class).hasMessageContaining("propre document");
            assertThatThrownBy(() -> signe.cosigner(CHEFFE, meme(), LE, UUID.randomUUID()))
                    .isInstanceOf(AccesRefuse.class).hasMessageContaining("SUPERVISION");
            assertThatThrownBy(() -> signe.approuver(CHEFFE, meme(), LE, UUID.randomUUID()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("aucune approbation");
            assertThatThrownBy(() -> signe(regle(null, "PILOTAGE")).approuver(SUPERVISEUR, meme(), LE,
                    UUID.randomUUID())).isInstanceOf(AccesRefuse.class).hasMessageContaining("approbation");
            assertThatThrownBy(() -> signe(regle(null, "PILOTAGE")).approuver(CHEFFE, meme(), LE, UUID.randomUUID())
                    .approuver(CHEFFE, meme(), LE, UUID.randomUUID()))
                    .isInstanceOf(ActeDeSignatureEnConflit.class).hasMessageContaining("approbation");
        }

        @Test
        @DisplayName("une étape déjà donnée ne se redonne pas : conflit")
        void dejaDonnee() {
            DossierDeSignature cosigne = signe(regle("SUPERVISION", null)).cosigner(SUPERVISEUR, meme(), LE,
                    UUID.randomUUID());
            Intervenant autre = new Intervenant("sup.autre", "Autre", List.of(SUPERVISION), Optional.empty());
            assertThatThrownBy(() -> cosigne.cosigner(autre, meme(), LE, UUID.randomUUID()))
                    .isInstanceOf(ActeDeSignatureEnConflit.class).hasMessageContaining("déjà donnée");
        }

        @Test
        @DisplayName("un contenu dont l'empreinte a changé ne reçoit aucune décision : conflit")
        void contenuChange() {
            assertThatThrownBy(() -> signe(regle("SUPERVISION", null)).cosigner(SUPERVISEUR,
                    EmpreinteDuContenu.de("modifié"), LE, UUID.randomUUID()))
                    .isInstanceOf(ActeDeSignatureEnConflit.class).hasMessageContaining("n'est plus celui");
        }

        @Test
        @DisplayName("un refus se motive et clôt le circuit")
        void refus() {
            DossierDeSignature signe = signe(regle("SUPERVISION", "PILOTAGE"));
            assertThatThrownBy(() -> signe.refuser(Etape.COSIGNATURE, SUPERVISEUR, meme(), LE, UUID.randomUUID(), " "))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("se motive");
            assertThatThrownBy(() -> signe.refuser(Etape.SIGNATURE, SUPERVISEUR, meme(), LE, UUID.randomUUID(), "m"))
                    .isInstanceOf(RegleMetierViolee.class);

            DossierDeSignature refuse = signe.refuser(Etape.COSIGNATURE, SUPERVISEUR, meme(), LE, UUID.randomUUID(),
                    " Objectif imprécis ");
            assertThat(refuse.etat()).isEqualTo(EtatDeSignature.REFUSE);
            assertThat(refuse.dernierActe().motif()).contains("Objectif imprécis");
            assertThat(refuse.dernierActe().issue()).isEqualTo(Issue.REFUSEE);
            assertThat(refuse.etapeAttendue()).isEmpty();
            assertThatThrownBy(() -> refuse.approuver(CHEFFE, meme(), LE, UUID.randomUUID()))
                    .isInstanceOf(ActeDeSignatureEnConflit.class).hasMessageContaining("refusé");
        }

        @Test
        @DisplayName("l'approbation aussi se refuse")
        void refusDApprobation() {
            DossierDeSignature refuse = signe(regle(null, "PILOTAGE")).refuser(Etape.APPROBATION, CHEFFE, meme(), LE,
                    UUID.randomUUID(), "Hors de mon programme");
            assertThat(refuse.etat()).isEqualTo(EtatDeSignature.REFUSE);
        }
    }

    @Nested
    @DisplayName("invariantes des actes et du dossier")
    class Invariantes {

        Signataire signataire() {
            return new Signataire("a", "A", INTERVENANT, null);
        }

        @Test
        void acte() {
            assertThat(signataire().profession()).isEmpty();
            UUID id = UUID.randomUUID();
            assertThatThrownBy(() -> new ActeDeSignature(id, null, Issue.ACCORDEE, signataire(), LE, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ActeDeSignature(id, Etape.SIGNATURE, null, signataire(), LE, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ActeDeSignature(id, Etape.SIGNATURE, Issue.ACCORDEE, null, LE, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ActeDeSignature(id, Etape.SIGNATURE, Issue.ACCORDEE, signataire(), null, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ActeDeSignature(id, Etape.COSIGNATURE, Issue.REFUSEE, signataire(), LE,
                    Optional.of("m".repeat(1001)))).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ActeDeSignature(id, Etape.SIGNATURE, Issue.REFUSEE, signataire(), LE,
                    Optional.of("m"))).isInstanceOf(RegleMetierViolee.class);
            assertThat(new ActeDeSignature(id, Etape.SIGNATURE, Issue.ACCORDEE, signataire(), LE, Optional.of("note"))
                    .motif()).contains("note");
        }

        @Test
        void signataireEtRole() {
            assertThatThrownBy(() -> new Signataire(null, "A", INTERVENANT, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Signataire(" ", "A", INTERVENANT, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Signataire("a", null, INTERVENANT, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Signataire("a", " ", INTERVENANT, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Intervenant.Role(null, "l")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Intervenant.Role(" ", "l")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Intervenant.Role("C", null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Intervenant.Role("C", " ")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Intervenant(null, "n", List.of(), Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Intervenant(" ", "n", List.of(), Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThat(new Intervenant("a", " ", List.of(), Optional.empty()).nom()).isEqualTo("a");
            Intervenant intervenant = new Intervenant("a", " Nom ", List.of(INTERVENANT), Optional.of(" "));
            assertThat(intervenant.nom()).isEqualTo("Nom");
            assertThat(intervenant.profession()).isEmpty();
            assertThat(intervenant.role("INTERVENANT")).contains(INTERVENANT);
            assertThat(intervenant.role("PILOTAGE")).isEmpty();
        }

        @Test
        @DisplayName("un dossier commence par la signature; un document signé porte ce qui le désigne")
        void dossier() {
            DossierDeSignature dossier = signe(regle(null, null));
            ActeDeSignature cosignature = new ActeDeSignature(UUID.randomUUID(), Etape.COSIGNATURE, Issue.ACCORDEE,
                    new Signataire("a", "A", INTERVENANT, Optional.empty()), LE, Optional.empty());
            assertThatThrownBy(() -> DossierDeSignature.reconstituer(dossier.document(), dossier.regle(), List.of()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> DossierDeSignature.reconstituer(dossier.document(), dossier.regle(),
                    List.of(cosignature))).isInstanceOf(RegleMetierViolee.class);
            assertThat(DossierDeSignature.reconstituer(dossier.document(), dossier.regle(), dossier.actes()).etat())
                    .isEqualTo(EtatDeSignature.SIGNE);
            DossierDeSignature.Signe document = dossier.document();
            UUID id = document.identifiant();
            DocumentSignable.Reference reference = document.reference();
            EmpreinteDuContenu empreinte = document.empreinte();
            assertThatThrownBy(() -> new DossierDeSignature.Signe(id, reference, null, USAGER, "a", "t", empreinte))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DossierDeSignature.Signe(id, reference, ICI, null, "a", "t", empreinte))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DossierDeSignature.Signe(id, reference, ICI, USAGER, null, "t", empreinte))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DossierDeSignature.Signe(id, reference, ICI, USAGER, "a", null, empreinte))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        void conflit() {
            assertThat(new ActeDeSignatureEnConflit("m")).hasMessage("m");
        }
    }
}
