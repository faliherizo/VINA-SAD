package ca.vinaitsolution.telesoin.application.signature;

import static ca.vinaitsolution.telesoin.application.signature.MondeDesSignatures.ADMINISTRATRICE;
import static ca.vinaitsolution.telesoin.application.signature.MondeDesSignatures.AUJOURD_HUI;
import static ca.vinaitsolution.telesoin.application.signature.MondeDesSignatures.AUTRICE;
import static ca.vinaitsolution.telesoin.application.signature.MondeDesSignatures.CHEFFE;
import static ca.vinaitsolution.telesoin.application.signature.MondeDesSignatures.INSCRIPTION;
import static ca.vinaitsolution.telesoin.application.signature.MondeDesSignatures.SUPERVISEUR;
import static ca.vinaitsolution.telesoin.application.signature.MondeDesSignatures.SUPERVISION;
import static ca.vinaitsolution.telesoin.application.signature.MondeDesSignatures.VOISINE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.Action;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueDesRegles;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueDuDocument;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.signature.ActeDeSignatureEnConflit;
import ca.vinaitsolution.telesoin.domain.signature.Etape;
import ca.vinaitsolution.telesoin.domain.signature.EtatDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.Issue;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Devis 4.8 — signature des documents cliniques, cas d'utilisation (ADR-0041)")
class SignaturesApplicationTest {

    private final MondeDesSignatures monde = new MondeDesSignatures();

    @Nested
    @DisplayName("lire et signer")
    class Signer {

        @Test
        @DisplayName("sans règle : non signé, seule l'autrice peut signer; la signature fige le contenu")
        void signatureSansRegle() {
            VueDuDocument avant = monde.signer.consulter(AUTRICE, monde.usager, monde.duPlan());
            assertThat(avant.etat()).isEqualTo(EtatDeSignature.NON_SIGNE);
            assertThat(avant.actions()).containsExactly(Action.SIGNER);
            assertThat(avant.regle()).isNull();
            assertThat(avant.integre()).isNull();
            assertThat(avant.titre()).isEqualTo("PTI — version 1");
            assertThat(avant.libelleDuType()).isEqualTo("Version de plan d'intervention");
            assertThat(monde.signer.consulter(CHEFFE, monde.usager, monde.duPlan()).actions()).isEmpty();

            VueDuDocument signe = monde.signer.signer(AUTRICE, monde.usager, monde.duPlan());
            assertThat(signe.etat()).isEqualTo(EtatDeSignature.SIGNE);
            assertThat(signe.empreinte()).hasSize(64);
            assertThat(signe.integre()).isTrue();
            assertThat(signe.regle()).isNull();
            assertThat(signe.fuseau()).isEqualTo("America/Toronto");
            assertThat(signe.actes()).singleElement().satisfies(acte -> {
                assertThat(acte.nom()).isEqualTo("Julie Tremblay");
                assertThat(acte.profession()).isEqualTo("Infirmière ou infirmier");
                assertThat(acte.qualite().code()).isEqualTo("INTERVENANT");
                assertThat(acte.leLocal()).isEqualTo("2026-11-19 10:00");
                assertThat(acte.motif()).isNull();
            });
            assertThat(signe.actions()).isEmpty();
        }

        @Test
        @DisplayName("règle « signature requise » : à signer; un document signé ne se signe pas deux fois (409)")
        void dejaSigne() {
            monde.regle("version-de-plan", null, null);
            VueDuDocument avant = monde.signer.consulter(AUTRICE, monde.usager, monde.duPlan());
            assertThat(avant.etat()).isEqualTo(EtatDeSignature.A_SIGNER);
            assertThat(avant.regle().version()).isEqualTo(1);
            assertThat(avant.regle().publication().motif()).isEqualTo("Règle d'essai");
            assertThat(monde.signer.signer(AUTRICE, monde.usager, monde.duPlan()).regle().version()).isEqualTo(1);
            assertThatThrownBy(() -> monde.signer.signer(AUTRICE, monde.usager, monde.duPlan()))
                    .isInstanceOf(ActeDeSignatureEnConflit.class);
        }

        @Test
        @DisplayName("une fiche d'intervenant se signe; une réponse de l'usager n'est pas un document signable")
        void fiches() {
            assertThat(monde.signer.signer(AUTRICE, monde.usager, monde.deLaFiche()).titre())
                    .isEqualTo("Évaluation de plaie");
            assertThatThrownBy(() -> monde.signer.consulter(AUTRICE, monde.usager,
                    new SignerLesDocuments.Designation("fiche-de-formulaire", monde.ficheDeLUsager.toString())))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("une note d'intervention et son addenda se signent chacun; un identifiant mal formé est introuvable")
        void notesEtAddenda() {
            String note = monde.note.identifiant().toString();
            String addenda = NotesDInterventionSignables.identifiant(monde.note.identifiant(),
                    monde.addenda.identifiant());
            assertThat(monde.signer.signer(AUTRICE, monde.usager,
                    new SignerLesDocuments.Designation("note-d-intervention", note)).titre())
                    .isEqualTo("Note d'intervention");
            assertThat(monde.signer.signer(AUTRICE, monde.usager,
                    new SignerLesDocuments.Designation("addenda-de-note", addenda)).titre())
                    .isEqualTo("Addenda d'une note d'intervention");
            for (SignerLesDocuments.Designation inconnue : java.util.List.of(
                    new SignerLesDocuments.Designation("note-d-intervention", "pas-un-uuid"),
                    new SignerLesDocuments.Designation("note-d-intervention", java.util.UUID.randomUUID().toString()),
                    new SignerLesDocuments.Designation("addenda-de-note", note),
                    new SignerLesDocuments.Designation("addenda-de-note", NotesDInterventionSignables.identifiant(
                            monde.note.identifiant(), java.util.UUID.randomUUID())),
                    new SignerLesDocuments.Designation("addenda-de-note", NotesDInterventionSignables.identifiant(
                            java.util.UUID.randomUUID(), monde.addenda.identifiant())))) {
                assertThatThrownBy(() -> monde.signer.consulter(AUTRICE, monde.usager, inconnue))
                        .as(inconnue.toString()).isInstanceOf(RessourceIntrouvable.class);
            }
            assertThatThrownBy(() -> monde.signer.consulter(VOISINE, monde.usager,
                    new SignerLesDocuments.Designation("note-d-intervention", note))).isNotNull();
        }

        @Test
        @DisplayName("seule l'autrice signe; sans permission, rien; type, document ou usager inconnus : introuvables")
        void refus() {
            assertThatThrownBy(() -> monde.signer.signer(SUPERVISEUR, monde.usager, monde.duPlan()))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> monde.signer.signer(CHEFFE, monde.usager, monde.duPlan()))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> monde.signer.consulter(INSCRIPTION, monde.usager, monde.duPlan()))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> monde.signer.consulter(AUTRICE, monde.usager,
                    new SignerLesDocuments.Designation("note", "x"))).isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> monde.signer.consulter(AUTRICE, monde.usager,
                    new SignerLesDocuments.Designation("Mal Formé", "x"))).isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> monde.signer.consulter(AUTRICE, monde.usager,
                    new SignerLesDocuments.Designation("version-de-plan", monde.plan + "-v2")))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> monde.signer.consulter(AUTRICE, monde.usager,
                    new SignerLesDocuments.Designation("version-de-plan", "pas-un-plan")))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> monde.signer.consulter(VOISINE, monde.usager, monde.duPlan()))
                    .isInstanceOf(RessourceIntrouvable.class);
        }
    }

    @Nested
    @DisplayName("cosigner, approuver, refuser")
    class Suite {

        @Test
        @DisplayName("circuit complet : la file montre à chacun ce qui lui revient, puis se vide")
        void circuit() {
            monde.regle("version-de-plan", SUPERVISION, "PILOTAGE");
            monde.signer.signer(AUTRICE, monde.usager, monde.duPlan());
            assertThat(monde.file.aTraiter(CHEFFE)).isEmpty();
            assertThat(monde.file.aTraiter(AUTRICE)).isEmpty();
            assertThat(monde.file.aTraiter(SUPERVISEUR)).singleElement().satisfies(item -> {
                assertThat(item.etape()).isEqualTo(Etape.COSIGNATURE);
                assertThat(item.role().libelle()).isEqualTo("Supervision clinique");
                assertThat(item.nomDeLUsager()).contains("Gagnon");
                assertThat(item.auteur()).isEqualTo("Julie Tremblay");
                assertThat(item.signeLeLocal()).isEqualTo("2026-11-19 10:00");
                assertThat(item.document()).isEqualTo(monde.versionDuPlan());
            });
            assertThat(monde.signer.consulter(SUPERVISEUR, monde.usager, monde.duPlan()).actions())
                    .containsExactly(Action.COSIGNER);

            VueDuDocument cosigne = monde.signer.cosigner(SUPERVISEUR, monde.usager, monde.duPlan());
            assertThat(cosigne.etat()).isEqualTo(EtatDeSignature.EN_ATTENTE_D_APPROBATION);
            assertThat(cosigne.regle().cosignataire().libelle()).isEqualTo("Supervision clinique");
            assertThat(monde.file.aTraiter(SUPERVISEUR)).isEmpty();
            assertThat(monde.file.aTraiter(CHEFFE)).singleElement()
                    .satisfies(item -> assertThat(item.etape()).isEqualTo(Etape.APPROBATION));
            assertThat(monde.signer.consulter(CHEFFE, monde.usager, monde.duPlan()).actions())
                    .containsExactly(Action.APPROUVER);

            VueDuDocument approuve = monde.signer.approuver(CHEFFE, monde.usager, monde.duPlan());
            assertThat(approuve.etat()).isEqualTo(EtatDeSignature.SIGNE);
            assertThat(approuve.actes()).extracting(VuesDesSignatures.VueActe::etape)
                    .containsExactly(Etape.SIGNATURE, Etape.COSIGNATURE, Etape.APPROBATION);
            assertThat(monde.file.aTraiter(CHEFFE)).isEmpty();
        }

        @Test
        @DisplayName("la file écarte une étape sans sa permission, et un usager hors de la portée d'équipe")
        void fileFiltree() {
            monde.regle("version-de-plan", SUPERVISION, "PILOTAGE");
            monde.signer.signer(AUTRICE, monde.usager, monde.duPlan());
            ContexteAutorisation horsEquipe = new ContexteAutorisation("sup.roy", MondeDesSignatures.ICI, Set.of(),
                    Set.of(Role.ROLE_TS_INTERVENANT), Set.of(SignerLesDocuments.CONSULTER, SignerLesDocuments.COSIGNER),
                    Set.of(SignerLesDocuments.COSIGNER));
            assertThat(monde.file.aTraiter(horsEquipe)).isEmpty();
            monde.signer.cosigner(SUPERVISEUR, monde.usager, monde.duPlan());
            ContexteAutorisation sansApprouver = new ContexteAutorisation("chef.cote", MondeDesSignatures.ICI,
                    Set.of(), Set.of(Role.ROLE_TS_PILOTAGE), Set.of(SignerLesDocuments.CONSULTER));
            assertThat(monde.file.aTraiter(sansApprouver)).isEmpty();
            assertThat(monde.file.aTraiter(CHEFFE)).hasSize(1);
        }

        @Test
        @DisplayName("la version de plan nomme ses responsables dans sa forme signée : un changement les y verrait")
        void formeCanoniqueDuPlan() {
            String contenu = new ca.vinaitsolution.telesoin.application.plan.VersionsDePlanSignables(monde.plans,
                    monde.referentiels.consultation())
                    .document(AUTRICE, monde.usager, monde.versionDuPlan()).orElseThrow().contenuCanonique();
            assertThat(contenu).contains("element.1.responsable.1=INTERVENANT|inf.tremblay|Julie Tremblay\n")
                    .contains("element.1.responsable.2=PARTENAIRE||Pharmacie du quartier\n")
                    .startsWith("nature=version-de-plan\n");
        }

        @Test
        @DisplayName("un refus se motive, clôt le circuit et se lit au document")
        void refus() {
            monde.regle("version-de-plan", SUPERVISION, null);
            monde.signer.signer(AUTRICE, monde.usager, monde.duPlan());
            VueDuDocument refuse = monde.signer.refuser(SUPERVISEUR, monde.usager, monde.duPlan(), Etape.COSIGNATURE,
                    "Objectif imprécis");
            assertThat(refuse.etat()).isEqualTo(EtatDeSignature.REFUSE);
            assertThat(refuse.actes().get(1).issue()).isEqualTo(Issue.REFUSEE);
            assertThat(refuse.actes().get(1).motif()).isEqualTo("Objectif imprécis");
            assertThatThrownBy(() -> monde.signer.cosigner(SUPERVISEUR, monde.usager, monde.duPlan()))
                    .isInstanceOf(ActeDeSignatureEnConflit.class);
        }

        @Test
        @DisplayName("l'approbation aussi se refuse, sous la permission d'approuver")
        void refusDApprobation() {
            monde.regle("version-de-plan", null, "PILOTAGE");
            monde.signer.signer(AUTRICE, monde.usager, monde.duPlan());
            assertThat(monde.signer.refuser(CHEFFE, monde.usager, monde.duPlan(), Etape.APPROBATION, "Hors programme")
                    .etat()).isEqualTo(EtatDeSignature.REFUSE);
        }

        @Test
        @DisplayName("avant la signature, rien ne s'ajoute (409); un rôle retiré ne cosigne plus")
        void gardes() {
            monde.regle("version-de-plan", SUPERVISION, null);
            assertThatThrownBy(() -> monde.signer.cosigner(SUPERVISEUR, monde.usager, monde.duPlan()))
                    .isInstanceOf(ActeDeSignatureEnConflit.class);
            monde.signer.signer(AUTRICE, monde.usager, monde.duPlan());
            assertThatThrownBy(() -> monde.signer.approuver(CHEFFE, monde.usager, monde.duPlan()))
                    .isInstanceOf(RegleMetierViolee.class);
            monde.retirerLaSupervision();
            assertThat(monde.file.aTraiter(SUPERVISEUR)).isEmpty();
            assertThat(monde.signer.consulter(SUPERVISEUR, monde.usager, monde.duPlan()).actions()).isEmpty();
            assertThatThrownBy(() -> monde.signer.cosigner(SUPERVISEUR, monde.usager, monde.duPlan()))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> monde.file.aTraiter(INSCRIPTION)).isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("règles configurées")
    class Regles {

        @Test
        @DisplayName("les types offerts, leurs versions et les rôles actifs; publier ajoute une version")
        void publier() {
            VueDesRegles vierges = monde.configurer.regles(ADMINISTRATRICE);
            assertThat(vierges.aujourdHui()).isEqualTo(AUJOURD_HUI);
            assertThat(vierges.types()).extracting(VuesDesSignatures.VueDuType::code)
                    .containsExactly("addenda-de-note", "fiche-de-formulaire", "note-d-intervention", "version-de-plan");
            assertThat(vierges.roles()).extracting(VuesDesSignatures.VueRole::code)
                    .contains(SUPERVISION, "PILOTAGE").doesNotContain("ANCIEN");

            monde.regle("version-de-plan", SUPERVISION, null);
            VueDesRegles apres = monde.configurer.publier(ADMINISTRATRICE, new ConfigurerLesSignatures.NouvelleRegle(
                    "version-de-plan", AUJOURD_HUI.plusDays(5), true, null, "PILOTAGE", "Approbation au programme"));
            VuesDesSignatures.VueDuType plans = apres.types().stream()
                    .filter(type -> type.code().equals("version-de-plan")).findFirst().orElseThrow();
            assertThat(plans.versions()).hasSize(2);
            assertThat(plans.enVigueur().version()).isEqualTo(1);
            assertThat(plans.versions().get(1).approbateur().code()).isEqualTo("PILOTAGE");
            assertThat(plans.versions().get(1).publication().par()).isEqualTo("admin.gagnon");
        }

        @Test
        @DisplayName("refus : sans la permission, un rôle inactif ou inconnu, une date passée, un type inconnu")
        void refus() {
            assertThatThrownBy(() -> monde.configurer.regles(AUTRICE)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> nouvelle("version-de-plan", "ANCIEN", AUJOURD_HUI))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("ANCIEN");
            assertThatThrownBy(() -> nouvelle("version-de-plan", null, AUJOURD_HUI.minusDays(1)))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> nouvelle("note", null, AUJOURD_HUI)).isInstanceOf(RessourceIntrouvable.class);
        }

        private void nouvelle(String type, String role, java.time.LocalDate le) {
            monde.configurer.publier(ADMINISTRATRICE, new ConfigurerLesSignatures.NouvelleRegle(type, le, true, role,
                    null, "Motif"));
        }
    }

    @Test
    @DisplayName("le registre refuse deux sources pour un même type")
    void registre() {
        SourceDeDocuments source = new ca.vinaitsolution.telesoin.application.plan.VersionsDePlanSignables(monde.plans,
                    monde.referentiels.consultation());
        assertThatThrownBy(() -> new SourcesDeDocuments(List.of(source, source)))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new SourcesDeDocuments(List.of(source))
                .source(new ca.vinaitsolution.telesoin.domain.signature.TypeDeDocument("autre")))
                .isInstanceOf(RessourceIntrouvable.class);
        assertThat(QualitesDesIntervenants.libelle(List.of(), "INCONNU")).isEqualTo("INCONNU");
    }
}
