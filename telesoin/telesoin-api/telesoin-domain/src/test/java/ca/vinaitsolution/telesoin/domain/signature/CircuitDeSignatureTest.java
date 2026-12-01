package ca.vinaitsolution.telesoin.domain.signature;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RefusMotive;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("Addenda 1 Q18 et Q25 — circuit de signatures par groupes ordonnés, selon le type de plan (ADR-0173)")
class CircuitDeSignatureTest {

    static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.fromString("00000000-0000-0000-0000-000000000001"));
    static final TypeDeDocument PLAN = new TypeDeDocument("version-de-plan");
    static final Instant LE = Instant.parse("2026-12-01T15:00:00Z");
    static final LocalDate AUJOURD_HUI = LocalDate.of(2026, 12, 1);
    static final String SOINS = "3f1c2a4e-1b2c-4d5e-8f90-0a1b2c3d4e5f";
    static final Intervenant.Role INTERVENANT = new Intervenant.Role("INTERVENANT", "Intervenant");
    static final Intervenant.Role SUPERVISION = new Intervenant.Role("SUPERVISION", "Supervision clinique");
    static final Intervenant.Role PILOTAGE = new Intervenant.Role("PILOTAGE", "Pilotage clinique");
    static final Intervenant AUTEUR = new Intervenant("inf.tremblay", "Julie Tremblay", List.of(INTERVENANT),
            Optional.empty());
    static final Intervenant ROY = new Intervenant("sup.roy", "Marc Roy", List.of(SUPERVISION), Optional.empty());
    static final Intervenant LEBLANC = new Intervenant("sup.leblanc", "Anne Leblanc", List.of(SUPERVISION),
            Optional.empty());
    static final Intervenant COTE = new Intervenant("chef.cote", "Ève Côté", List.of(PILOTAGE), Optional.empty(),
            List.of(new Intervenant.Equipe(SOINS, "Équipe de soins à domicile")));
    static final Intervenant SANS_GROUPE = new Intervenant("x.dube", "Luc Dubé", List.of(INTERVENANT), Optional.empty());

    static EtapeDuCircuit etape(int rang, Etape nature, GroupeDeSignataires groupe, int nombre) {
        return new EtapeDuCircuit(rang, nature, groupe, nombre);
    }

    /** Deux cosignatures de la supervision, puis l'approbation de l'équipe de soins. */
    static ExigencesDeSignature circuitPsi() {
        return new ExigencesDeSignature(true, List.of(
                etape(1, Etape.COSIGNATURE, GroupeDeSignataires.role("SUPERVISION"), 2),
                etape(2, Etape.APPROBATION, GroupeDeSignataires.equipe(SOINS), 1)));
    }

    static DossierDeSignature signe(ExigencesDeSignature exigences) {
        DocumentSignable document = new DocumentSignable(new DocumentSignable.Reference(PLAN, "plan-1-v1"), ICI, USAGER,
                "inf.tremblay", "PSI — v1", "contenu", new Declinaison(SOINS), false);
        return DossierDeSignature.signer(UUID.randomUUID(), document,
                new DossierDeSignature.RegleAppliquee(1, exigences), AUTEUR, LE, UUID.randomUUID());
    }

    static EmpreinteDuContenu meme() {
        return EmpreinteDuContenu.de("contenu");
    }

    static String cle(RuntimeException refus) {
        return ((RefusMotive) refus).motif().orElseThrow().cle();
    }

    @Nested
    @DisplayName("les groupes, les étapes et les déclinaisons")
    class Valeurs {

        @Test
        @DisplayName("un rôle se nomme par son code, une équipe par son identifiant; l'appartenance se lit sur la personne")
        void groupes() {
            assertThat(GroupeDeSignataires.role(" SUPERVISION ").code()).isEqualTo("SUPERVISION");
            assertThat(GroupeDeSignataires.role("SUPERVISION").comprend(ROY)).isTrue();
            assertThat(GroupeDeSignataires.role("SUPERVISION").comprend(COTE)).isFalse();
            assertThat(GroupeDeSignataires.equipe(SOINS).comprend(COTE)).isTrue();
            assertThat(GroupeDeSignataires.equipe(SOINS).comprend(ROY)).isFalse();
            assertThat(GroupeDeSignataires.equipe(SOINS).signataire(COTE, Etape.APPROBATION).qualite())
                    .isEqualTo(new Intervenant.Role(SOINS, "Équipe de soins à domicile"));
            assertThat(GroupeDeSignataires.role("SUPERVISION").signataire(ROY, Etape.COSIGNATURE).qualite())
                    .isEqualTo(SUPERVISION);
        }

        @ParameterizedTest
        @ValueSource(strings = {"", "supervision", "S", "SUPER-VISION"})
        @DisplayName("un code de rôle mal formé est refusé, sous sa clé")
        void roleInvalide(String code) {
            assertThatThrownBy(() -> GroupeDeSignataires.role(code)).isInstanceOf(RegleMetierViolee.class)
                    .satisfies(refus -> assertThat(cle((RuntimeException) refus))
                            .isEqualTo("refus.domaine.signature.circuit.groupe-invalide"));
        }

        @Test
        @DisplayName("une équipe se désigne par un identifiant; un groupe a toujours sa nature")
        void equipeInvalide() {
            assertThatThrownBy(() -> GroupeDeSignataires.equipe("SOINS")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> GroupeDeSignataires.equipe(null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new GroupeDeSignataires(null, "SUPERVISION")).isInstanceOf(RegleMetierViolee.class)
                    .satisfies(refus -> assertThat(cle((RuntimeException) refus))
                            .isEqualTo("refus.domaine.signature.circuit.groupe-sans-nature"));
        }

        @Test
        @DisplayName("une étape est une cosignature ou une approbation, rangée à partir de 1, de 1 à 10 signatures")
        void etapes() {
            GroupeDeSignataires groupe = GroupeDeSignataires.role("SUPERVISION");
            assertThat(etape(1, Etape.COSIGNATURE, groupe, EtapeDuCircuit.AU_PLUS).signaturesRequises()).isEqualTo(10);
            assertThatThrownBy(() -> etape(1, Etape.SIGNATURE, groupe, 1)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> etape(1, null, groupe, 1)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> etape(1, Etape.COSIGNATURE, null, 1)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> etape(0, Etape.COSIGNATURE, groupe, 1)).isInstanceOf(RegleMetierViolee.class)
                    .satisfies(refus -> assertThat(cle((RuntimeException) refus))
                            .isEqualTo("refus.domaine.signature.circuit.rang-invalide"));
            assertThatThrownBy(() -> etape(1, Etape.COSIGNATURE, groupe, 0)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> etape(1, Etape.COSIGNATURE, groupe, 11)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("10");
        }

        @Test
        @DisplayName("une déclinaison est « * » (tout le type) ou un code; elle se dit générale ou non")
        void declinaisons() {
            assertThat(Declinaison.GENERALE.estGenerale()).isTrue();
            assertThat(new Declinaison(SOINS).estGenerale()).isFalse();
            assertThatThrownBy(() -> new Declinaison(null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Declinaison("-x")).isInstanceOf(RegleMetierViolee.class)
                    .satisfies(refus -> assertThat(cle((RuntimeException) refus))
                            .isEqualTo("refus.domaine.signature.circuit.declinaison-invalide"));
        }

        @Test
        @DisplayName("un document sans déclinaison relève de la règle générale; une équipe porte son identifiant et son libellé")
        void documentEtEquipe() {
            DocumentSignable fiche = new DocumentSignable(new DocumentSignable.Reference(PLAN, "f-1"), ICI, USAGER, "a",
                    "Fiche", "x");
            assertThat(fiche.declinaison()).isEqualTo(Declinaison.GENERALE);
            assertThat(fiche.estRemplace()).isFalse();
            assertThat(new DocumentSignable(fiche.reference(), ICI, USAGER, "a", "Fiche", "x", null, true).declinaison())
                    .isEqualTo(Declinaison.GENERALE);
            assertThatThrownBy(() -> new Intervenant.Equipe(" ", "x")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Intervenant.Equipe("x", null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Intervenant.Equipe(null, "x")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Intervenant.Equipe("x", " ")).isInstanceOf(RegleMetierViolee.class);
            assertThat(new Intervenant("a", "A", List.of(), Optional.empty(), null).equipes()).isEmpty();
            assertThat(COTE.equipe(SOINS)).isPresent();
            assertThat(COTE.equipe("autre")).isEmpty();
        }
    }

    @Nested
    @DisplayName("le circuit d'une règle")
    class LeCircuit {

        @Test
        @DisplayName("les étapes se suivent de 1 à N, au plus 10, et suivent toujours la signature de l'auteur")
        void forme() {
            GroupeDeSignataires groupe = GroupeDeSignataires.role("SUPERVISION");
            assertThat(new ExigencesDeSignature(true, null).etapes()).isEmpty();
            assertThatThrownBy(() -> new ExigencesDeSignature(true, List.of(etape(2, Etape.COSIGNATURE, groupe, 1))))
                    .isInstanceOf(RegleMetierViolee.class).satisfies(refus -> assertThat(cle((RuntimeException) refus))
                            .isEqualTo("refus.domaine.signature.circuit.ordre-des-etapes"));
            List<EtapeDuCircuit> onze = IntStream.rangeClosed(1, 11)
                    .mapToObj(rang -> etape(rang, Etape.COSIGNATURE, groupe, 1)).toList();
            assertThatThrownBy(() -> new ExigencesDeSignature(true, onze)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("10 étapes");
            assertThatThrownBy(() -> new ExigencesDeSignature(false, List.of(etape(1, Etape.COSIGNATURE, groupe, 1))))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("exigez d'abord la signature");
        }

        @Test
        @DisplayName("la règle d'avant la matrice est un circuit équivalent : cosignature au rang 1, approbation ensuite")
        void repriseDeLaRegleClassique() {
            ExigencesDeSignature classique = new ExigencesDeSignature(true, Optional.of("SUPERVISION"),
                    Optional.of("PILOTAGE"));
            assertThat(classique.etapes()).containsExactly(
                    etape(1, Etape.COSIGNATURE, GroupeDeSignataires.role("SUPERVISION"), 1),
                    etape(2, Etape.APPROBATION, GroupeDeSignataires.role("PILOTAGE"), 1));
            assertThat(new ExigencesDeSignature(true, Optional.empty(), Optional.of("PILOTAGE")).etapes())
                    .containsExactly(etape(1, Etape.APPROBATION, GroupeDeSignataires.role("PILOTAGE"), 1));
            assertThat(new ExigencesDeSignature(true, null, Optional.of(" ")).etapes()).isEmpty();
            assertThat(classique.roleCosignataire()).contains("SUPERVISION");
            assertThat(classique.roleApprobateur()).contains("PILOTAGE");
            assertThat(classique.signaturesAttendues()).isEqualTo(2);
        }

        @Test
        @DisplayName("le rôle d'une nature se lit sur la première étape confiée à un rôle; une équipe n'en donne aucun")
        void lectureDesRoles() {
            ExigencesDeSignature psi = circuitPsi();
            assertThat(psi.exige(Etape.APPROBATION)).isTrue();
            assertThat(psi.exige(Etape.SIGNATURE)).isFalse();
            assertThat(psi.roleCosignataire()).contains("SUPERVISION");
            assertThat(psi.roleApprobateur()).isEmpty();
            assertThat(psi.signaturesAttendues()).isEqualTo(3);
        }

        @Test
        @DisplayName("la règle propre à la déclinaison l'emporte; sans elle en vigueur, la règle générale s'applique")
        void regleApplicable() {
            RegleDeSignature.Publication publication = new RegleDeSignature.Publication("admin", LE, "Matrice");
            ReglesDeSignature generales = ReglesDeSignature.de(ICI, PLAN, List.of(new RegleDeSignature(
                    UUID.randomUUID(), ICI, PLAN, 1, AUJOURD_HUI, ExigencesDeSignature.AUCUNE, publication)));
            Declinaison psi = new Declinaison(SOINS);
            ReglesDeSignature vides = ReglesDeSignature.de(ICI, PLAN, psi, List.of());
            RegleDeSignature propre = vides.publier(UUID.randomUUID(), AUJOURD_HUI.plusDays(10), circuitPsi(),
                    publication, AUJOURD_HUI);
            assertThat(propre.declinaison()).isEqualTo(psi);
            assertThat(propre.version()).isEqualTo(1);
            ReglesDeSignature propres = ReglesDeSignature.de(ICI, PLAN, psi, List.of(propre));
            assertThat(propres.declinaison()).isEqualTo(psi);

            assertThat(ReglesDeSignature.applicable(propres, generales, AUJOURD_HUI)).map(RegleDeSignature::declinaison)
                    .contains(Declinaison.GENERALE);
            assertThat(ReglesDeSignature.applicable(propres, generales, AUJOURD_HUI.plusDays(10)))
                    .map(RegleDeSignature::declinaison).contains(psi);
            assertThat(ReglesDeSignature.applicable(vides, ReglesDeSignature.de(ICI, PLAN, List.of()), AUJOURD_HUI))
                    .isEmpty();
        }

        @Test
        @DisplayName("les versions d'une règle portent toutes la même déclinaison; une version sans déclinaison est générale")
        void versionsDUneDeclinaison() {
            RegleDeSignature generale = new RegleDeSignature(UUID.randomUUID(), ICI, PLAN, null, 1, AUJOURD_HUI,
                    ExigencesDeSignature.AUCUNE, new RegleDeSignature.Publication("admin", LE, "m"));
            assertThat(generale.declinaison()).isEqualTo(Declinaison.GENERALE);
            assertThatThrownBy(() -> ReglesDeSignature.de(ICI, PLAN, new Declinaison(SOINS), List.of(generale)))
                    .isInstanceOf(RegleMetierViolee.class).satisfies(refus -> assertThat(cle((RuntimeException) refus))
                            .isEqualTo("refus.domaine.signature.circuit.versions-melangees"));
        }
    }

    @Test
    @DisplayName("la règle générale d'un type se lit par le port comme la déclinaison « * »")
    void regleGeneraleParLePort() {
        List<Declinaison> demandees = new ArrayList<>();
        DepotReglesDeSignature depot = new DepotReglesDeSignature() {
            @Override
            public void publier(RegleDeSignature regle) {
                throw new UnsupportedOperationException();
            }

            @Override
            public ReglesDeSignature regles(IdentifiantEtablissement etablissement, TypeDeDocument type,
                                            Declinaison declinaison) {
                demandees.add(declinaison);
                return ReglesDeSignature.de(etablissement, type, declinaison, List.of());
            }
        };
        assertThat(depot.regles(ICI, PLAN).declinaison()).isEqualTo(Declinaison.GENERALE);
        assertThat(demandees).containsExactly(Declinaison.GENERALE);
    }

    @Nested
    @DisplayName("le dossier parcourt le circuit")
    class LeParcours {

        @Test
        @DisplayName("une étape attend toutes ses signatures, de personnes distinctes, avant que la suivante s'ouvre")
        void etapesOrdonnees() {
            DossierDeSignature signe = signe(circuitPsi());
            assertThat(signe.etat()).isEqualTo(EtatDeSignature.EN_ATTENTE_DE_COSIGNATURE);
            assertThat(signe.etapeEnCours()).map(EtapeDuCircuit::rang).contains(1);
            assertThat(signe.etapeOuverteA(ROY)).contains(Etape.COSIGNATURE);
            assertThat(signe.etapeOuverteA(COTE)).isEmpty();

            DossierDeSignature uneFois = signe.cosigner(ROY, meme(), LE, UUID.randomUUID());
            assertThat(uneFois.ordreDuDernierActe()).isEqualTo(1);
            assertThat(uneFois.etat()).isEqualTo(EtatDeSignature.EN_ATTENTE_DE_COSIGNATURE);
            assertThat(uneFois.obtenuesA(circuitPsi().etapes().get(0))).isEqualTo(1);
            assertThat(uneFois.etapeOuverteA(ROY)).as("une même personne ne compte qu'une fois").isEmpty();
            assertThat(uneFois.etapeOuverteA(LEBLANC)).contains(Etape.COSIGNATURE);
            assertThatThrownBy(() -> uneFois.approuver(COTE, meme(), LE, UUID.randomUUID()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("cosignature")
                    .hasMessageContaining("étape 1");

            DossierDeSignature cosigne = uneFois.cosigner(LEBLANC, meme(), LE, UUID.randomUUID());
            assertThat(cosigne.etat()).isEqualTo(EtatDeSignature.EN_ATTENTE_D_APPROBATION);
            assertThat(cosigne.groupeAttendu()).contains(GroupeDeSignataires.equipe(SOINS));
            assertThat(cosigne.roleAttendu()).contains(SOINS);
            assertThat(cosigne.etapeOuverteA(COTE)).contains(Etape.APPROBATION);

            DossierDeSignature approuve = cosigne.approuver(COTE, meme(), LE, UUID.randomUUID());
            assertThat(approuve.etat()).isEqualTo(EtatDeSignature.SIGNE);
            assertThat(approuve.etapeEnCours()).isEmpty();
            assertThat(approuve.dernierActe().signataire().qualite().libelle()).isEqualTo("Équipe de soins à domicile");
            assertThat(approuve.actes()).extracting(approuve::rangDe).containsExactly(0, 1, 1, 2);
            assertThat(approuve.obtenuesA(circuitPsi().etapes().get(1))).isEqualTo(1);
        }

        @Test
        @DisplayName("une même personne ne décide qu'une fois; hors du groupe, le refus dit à qui revient l'étape")
        void qualites() {
            DossierDeSignature uneFois = signe(circuitPsi()).cosigner(ROY, meme(), LE, UUID.randomUUID());
            assertThatThrownBy(() -> uneFois.cosigner(ROY, meme(), LE, UUID.randomUUID()))
                    .isInstanceOf(ActeDeSignatureEnConflit.class).hasMessageContaining("qu'une fois");
            assertThatThrownBy(() -> uneFois.cosigner(SANS_GROUPE, meme(), LE, UUID.randomUUID()))
                    .isInstanceOf(AccesRefuse.class).hasMessageContaining("rôle « SUPERVISION »")
                    .satisfies(refus -> assertThat(cle((RuntimeException) refus))
                            .isEqualTo("refus.domaine.signature.circuit.hors-du-role"));
            DossierDeSignature cosigne = uneFois.cosigner(LEBLANC, meme(), LE, UUID.randomUUID());
            assertThatThrownBy(() -> cosigne.approuver(SANS_GROUPE, meme(), LE, UUID.randomUUID()))
                    .isInstanceOf(AccesRefuse.class).hasMessageContaining("l'équipe « " + SOINS + " »")
                    .satisfies(refus -> assertThat(cle((RuntimeException) refus))
                            .isEqualTo("refus.domaine.signature.circuit.hors-de-l-equipe"));
            assertThatThrownBy(() -> cosigne.cosigner(SANS_GROUPE, meme(), LE, UUID.randomUUID()))
                    .as("la cosignature est faite : l'étape ouverte est une approbation")
                    .isInstanceOf(ActeDeSignatureEnConflit.class).hasMessageContaining("déjà donnée");
        }

        @Test
        @DisplayName("une cosignature à venir après une approbation attend son tour")
        void natureAVenir() {
            ExigencesDeSignature alternees = new ExigencesDeSignature(true, List.of(
                    etape(1, Etape.APPROBATION, GroupeDeSignataires.role("PILOTAGE"), 1),
                    etape(2, Etape.APPROBATION, GroupeDeSignataires.equipe(SOINS), 1),
                    etape(3, Etape.COSIGNATURE, GroupeDeSignataires.role("SUPERVISION"), 1)));
            DossierDeSignature signe = signe(alternees);
            assertThat(signe.etat()).isEqualTo(EtatDeSignature.EN_ATTENTE_D_APPROBATION);
            assertThatThrownBy(() -> signe.cosigner(ROY, meme(), LE, UUID.randomUUID()))
                    .isInstanceOf(RegleMetierViolee.class).satisfies(refus -> assertThat(cle((RuntimeException) refus))
                            .isEqualTo("refus.domaine.signature.circuit.etape-precedente"));
            Intervenant cheffe = new Intervenant("chef.x", "X", List.of(PILOTAGE), Optional.empty());
            DossierDeSignature approuve = signe.approuver(cheffe, meme(), LE, UUID.randomUUID())
                    .approuver(COTE, meme(), LE, UUID.randomUUID());
            assertThat(approuve.etat()).isEqualTo(EtatDeSignature.EN_ATTENTE_DE_COSIGNATURE);
            assertThat(approuve.etapeEnCours()).map(EtapeDuCircuit::rang).contains(3);
        }

        @Test
        @DisplayName("un refus, à n'importe quelle étape, interrompt le circuit : rien ne s'ouvre plus sur ce contenu")
        void refusInterrompt() {
            DossierDeSignature cosigne = signe(circuitPsi()).cosigner(ROY, meme(), LE, UUID.randomUUID())
                    .cosigner(LEBLANC, meme(), LE, UUID.randomUUID());
            DossierDeSignature refuse = cosigne.refuser(Etape.APPROBATION, COTE, meme(), LE, UUID.randomUUID(),
                    "Retour à l'auteure : objectifs à préciser");
            assertThat(refuse.etat()).isEqualTo(EtatDeSignature.REFUSE);
            assertThat(refuse.etapeEnCours()).isEmpty();
            assertThat(refuse.rangDe(refuse.dernierActe())).isEqualTo(2);
            assertThat(refuse.obtenuesA(circuitPsi().etapes().get(0))).as("les signatures données restent").isEqualTo(2);
            assertThatThrownBy(() -> refuse.approuver(COTE, meme(), LE, UUID.randomUUID()))
                    .isInstanceOf(ActeDeSignatureEnConflit.class).hasMessageContaining("refusé");
            assertThatThrownBy(() -> refuse.refuser(Etape.COSIGNATURE, LEBLANC, meme(), LE, UUID.randomUUID(), "m"))
                    .isInstanceOf(ActeDeSignatureEnConflit.class);
        }

        @Test
        @DisplayName("un acte étranger au dossier se lit au rang 0; un circuit plein n'a plus de rang à donner")
        void rangs() {
            DossierDeSignature signe = signe(circuitPsi());
            ActeDeSignature etranger = new ActeDeSignature(UUID.randomUUID(), Etape.COSIGNATURE, Issue.ACCORDEE,
                    new Signataire("z", "Z", SUPERVISION, Optional.empty()), LE, Optional.empty());
            assertThat(signe.rangDe(etranger)).isZero();

            List<ActeDeSignature> actes = new ArrayList<>(signe.actes());
            IntStream.range(0, 4).forEach(rang -> actes.add(new ActeDeSignature(UUID.randomUUID(), Etape.COSIGNATURE,
                    Issue.ACCORDEE, new Signataire("p" + rang, "P", SUPERVISION, Optional.empty()), LE,
                    Optional.empty())));
            DossierDeSignature deborde = DossierDeSignature.reconstituer(signe.document(), signe.regle(), actes);
            assertThat(deborde.rangDe(deborde.dernierActe())).isEqualTo(2);
            assertThat(deborde.etat()).isEqualTo(EtatDeSignature.SIGNE);
        }

        @Test
        @DisplayName("la règle d'avant la matrice se parcourt comme avant")
        void regleClassique() {
            DossierDeSignature signe = signe(new ExigencesDeSignature(true, Optional.of("SUPERVISION"),
                    Optional.empty()));
            assertThatThrownBy(() -> signe.approuver(COTE, meme(), LE, UUID.randomUUID()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("aucune approbation");
            assertThat(signe.cosigner(ROY, meme(), LE, UUID.randomUUID()).etat()).isEqualTo(EtatDeSignature.SIGNE);
        }
    }
}
