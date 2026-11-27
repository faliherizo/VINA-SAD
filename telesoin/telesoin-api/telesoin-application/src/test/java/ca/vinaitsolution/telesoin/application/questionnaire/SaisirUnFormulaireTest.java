package ca.vinaitsolution.telesoin.application.questionnaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.FormulairesEnrichisEnMemoire;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import ca.vinaitsolution.telesoin.domain.questionnaire.Destination;
import ca.vinaitsolution.telesoin.domain.questionnaire.OrigineDuPreremplissage;
import ca.vinaitsolution.telesoin.domain.questionnaire.ProprietesDuChamp;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.SaisieEnCours;
import ca.vinaitsolution.telesoin.domain.questionnaire.SituationDeSaisie;
import ca.vinaitsolution.telesoin.domain.questionnaire.StatutDeSaisie;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Saisie progressive, préremplissage et applicabilité (critères 4.4, 4.5 et 4.9, ADR-0032). */
@DisplayName("Saisie progressive d'un formulaire de l'intervenant")
class SaisirUnFormulaireTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2026-11-19T15:00:00Z");
    private static final LocalDate AUJOURDHUI = LocalDate.of(2026, 11, 19);

    private final DepotsEnMemoire.Questionnaires formulaires = new DepotsEnMemoire.Questionnaires();
    private final FormulairesEnrichisEnMemoire.Saisies saisies = new FormulairesEnrichisEnMemoire.Saisies();
    private final DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
    private final AtomicLong compteur = new AtomicLong();
    private SituationDeSaisie situation = new SituationDeSaisie(Optional.of("INFIRMIERE"), Set.of(), Set.of(),
            Set.of(), Optional.of("T1"), Optional.of("DOMICILE"));
    private IdentifiantUsager usager;
    private SaisirUnFormulaire saisir;

    private final SourcesDuDossier dossier = new SourcesDuDossier() {
        @Override
        public List<SourceDeclaree> declarees() {
            return List.of(new SourceDeclaree("SANTE.ALLERGIES", "Allergies", TypeQuestion.TEXTE));
        }

        @Override
        public Map<String, OrigineDuPreremplissage> lire(ContexteAutorisation contexte, IdentifiantUsager lu,
                                                         Set<String> codes, Instant maintenant) {
            return Map.of("SANTE.ALLERGIES", new OrigineDuPreremplissage("SANTE.ALLERGIES", "Allergies",
                    "Pénicilline", maintenant));
        }
    };

    @BeforeEach
    void preparer() {
        Usager inscrit = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48531216"),
                "Tremblay", "Rita", LocalDate.of(1940, 11, 20), null, null), SourceUsager.SAISIE_MANUELLE,
                MAINTENANT, "inscription");
        usagers.enregistrer(inscrit);
        usager = inscrit.identifiant();
        formulaires.versions.add(evaluation("EVAL", Applicabilite.UNIVERSELLE));
        formulaires.versions.add(evaluation("INF-SEULEMENT", new Applicabilite(Set.of("INFIRMIERE"), null, null, null,
                null, Set.of("DOMICILE"))));
        formulaires.versions.add(evaluation("TS-SEULEMENT", new Applicabilite(Set.of("TRAVAILLEUSE_SOCIALE"), null,
                null, null, null, null)));
        saisir = new SaisirUnFormulaire(new SaisirUnFormulaire.Ports(formulaires, saisies, usagers,
                new CatalogueDesSourcesDuDossier(List.of(dossier)),
                (contexte, lu, contexteDIntervention) -> situation, etablissement -> Clock.fixed(MAINTENANT,
                ZoneOffset.ofHours(-5))), () -> new UUID(0xA3, compteur.incrementAndGet()),
                Clock.fixed(MAINTENANT, ZoneOffset.UTC));
    }

    private static VersionQuestionnaire evaluation(String code, Applicabilite applicabilite) {
        return new VersionQuestionnaire(code, 1, "Évaluation " + code, List.of(
                new Question("POIDS", "Poids", null, TypeQuestion.NUMERIQUE, List.of(), true),
                new Question("ALLERGIES", "Allergies", null, TypeQuestion.TEXTE, List.of(), false, null,
                        ProprietesDuChamp.depuis(null, null, null, "SANTE.ALLERGIES")),
                new Question("DOUBLE", "Double", null, TypeQuestion.CALCUL, List.of(), false, null,
                        ProprietesDuChamp.depuis(null, null, "POIDS * 2", null))),
                List.of(), Instant.EPOCH, Destination.INTERVENANT, List.of(), List.of(), applicabilite);
    }

    private static ContexteAutorisation intervenante(String qui) {
        return new ContexteAutorisation(qui, ICI, Set.of(), Set.of(Role.ROLE_TS_INTERVENANT));
    }

    private static final ContexteAutorisation INF = intervenante("inf.tremblay");

    private SaisirUnFormulaire.VueSaisie ouvrir(String code) {
        return saisir.ouvrir(INF, usager, new SaisirUnFormulaire.Ouverture(usager, code, "DOMICILE"));
    }

    @Test
    @DisplayName("propose les formulaires en vigueur qui s'appliquent à la situation, et seulement eux")
    void applicables() {
        assertThat(saisir.applicables(INF, usager, "DOMICILE")).extracting(VersionQuestionnaire::code)
                .containsExactlyInAnyOrder("EVAL", "INF-SEULEMENT");
        situation = SituationDeSaisie.inconnue();
        assertThat(saisir.applicables(INF, usager, null)).extracting(VersionQuestionnaire::code).containsExactly("EVAL");
    }

    @Test
    @DisplayName("ouvre une saisie préremplie, avec la provenance et la date du jour de l'établissement")
    void ouverture() {
        SaisirUnFormulaire.VueSaisie vue = ouvrir("EVAL");

        assertThat(vue.saisie().reponses()).containsExactly(Map.entry("ALLERGIES", "Pénicilline"));
        assertThat(vue.saisie().origines().get("ALLERGIES").libelle()).isEqualTo("Allergies");
        assertThat(vue.saisie().contexte()).contains("DOMICILE");
        assertThat(vue.version().code()).isEqualTo("EVAL");
        assertThat(vue.aujourdhui()).isEqualTo(AUJOURDHUI);
        assertThat(saisies.contenu).hasSize(1);
    }

    @Test
    @DisplayName("ADR-0143 : pour le paquet de tournée, lit les seules valeurs que déclarent les versions emportées")
    void preremplirLaTournee() {
        formulaires.versions.add(new VersionQuestionnaire("SANS", 1, "Sans source", List.of(
                new Question("POIDS", "Poids", null, TypeQuestion.NUMERIQUE, List.of(), true)),
                List.of(), Instant.EPOCH, Destination.INTERVENANT));
        formulaires.versions.add(new VersionQuestionnaire("USAGER", 1, "De l'usager", List.of(
                new Question("ALLERGIES", "Allergies", null, TypeQuestion.TEXTE, List.of(), false)),
                List.of(), Instant.EPOCH, Destination.USAGER));
        Map<String, Integer> emportees = new java.util.LinkedHashMap<>();
        emportees.put("EVAL", 1);
        emportees.put("SANS", 1);
        emportees.put("USAGER", 1);
        emportees.put("EVAL-V2", 2);
        Instant lueA = MAINTENANT.minusSeconds(60);

        Map<String, Map<String, OrigineDuPreremplissage>> lues = saisir.preremplirLaTournee(INF, usager, emportees, lueA);

        assertThat(lues).containsOnlyKeys("EVAL");
        assertThat(lues.get("EVAL")).containsOnlyKeys("ALLERGIES");
        assertThat(lues.get("EVAL").get("ALLERGIES").valeurLue()).isEqualTo("Pénicilline");
        assertThat(lues.get("EVAL").get("ALLERGIES").dateDeLaDonnee()).isEqualTo(lueA);
        ContexteAutorisation pilote = new ContexteAutorisation("pilote", ICI, Set.of(), Set.of(Role.ROLE_TS_PILOTAGE));
        assertThatThrownBy(() -> saisir.preremplirLaTournee(pilote, usager, emportees, lueA))
                .isInstanceOf(AccesRefuse.class);
        IdentifiantUsager ailleurs = new IdentifiantUsager(UUID.randomUUID());
        assertThatThrownBy(() -> saisir.preremplirLaTournee(INF, ailleurs, emportees, lueA))
                .isInstanceOf(RessourceIntrouvable.class);
    }

    @Test
    @DisplayName("refuse d'ouvrir un formulaire hors de son champ, en disant pourquoi, ou inexistant")
    void refus() {
        assertThatThrownBy(() -> ouvrir("TS-SEULEMENT")).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("ne s'applique pas").hasMessageContaining("profession");
        assertThatThrownBy(() -> ouvrir("INCONNU")).isInstanceOf(RessourceIntrouvable.class);
        IdentifiantUsager ailleurs = new IdentifiantUsager(UUID.randomUUID());
        assertThatThrownBy(() -> saisir.ouvrir(INF, ailleurs, new SaisirUnFormulaire.Ouverture(ailleurs, "EVAL", null)))
                .isInstanceOf(RessourceIntrouvable.class);
        ContexteAutorisation pilote = new ContexteAutorisation("pilote", ICI, Set.of(), Set.of(Role.ROLE_TS_PILOTAGE));
        assertThatThrownBy(() -> saisir.applicables(pilote, usager, null)).isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("enregistre au fil de la saisie, puis reprend la saisie avec sa version")
    void enregistrementEtReprise() {
        UUID identifiant = ouvrir("EVAL").saisie().identifiant();

        Instant retenu = saisir.enregistrer(INF, usager, identifiant, Map.of("POIDS", "72", "ALLERGIES", "Pénicilline"));
        SaisirUnFormulaire.VueSaisie reprise = saisir.reprendre(INF, usager, identifiant);

        assertThat(retenu).isEqualTo(MAINTENANT);
        assertThat(reprise.saisie().reponses()).containsEntry("POIDS", "72");
        assertThat(reprise.version().numeroVersion()).isOne();
        assertThat(saisir.enCours(INF, usager)).extracting(SaisieEnCours::identifiant).containsExactly(identifiant);
        assertThat(saisir.enCours(intervenante("autre"), usager)).isEmpty();
    }

    @Test
    @DisplayName("une saisie en cours n'est reprise que par son auteur, et seulement pour son usager")
    void appartenance() {
        UUID identifiant = ouvrir("EVAL").saisie().identifiant();

        assertThatThrownBy(() -> saisir.reprendre(intervenante("autre"), usager, identifiant))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> saisir.reprendre(INF, new IdentifiantUsager(UUID.randomUUID()), identifiant))
                .isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> saisir.reprendre(INF, usager, UUID.randomUUID()))
                .isInstanceOf(RessourceIntrouvable.class);
    }

    @Test
    @DisplayName("finalise en fiche revalidée au serveur, calcul compris, et garde la provenance de la fiche")
    void finalisation() {
        UUID identifiant = ouvrir("EVAL").saisie().identifiant();

        UUID fiche = saisir.finaliser(INF, usager, identifiant, Map.of("POIDS", "70", "ALLERGIES", "Pénicilline",
                "DOUBLE", "1"));

        assertThat(saisies.fiches).singleElement().satisfies(remplie -> {
            assertThat(remplie.identifiant()).isEqualTo(fiche);
            assertThat(remplie.reponses()).containsEntry("DOUBLE", "140");
        });
        assertThat(saisies.contenu.get(identifiant).statut()).isEqualTo(StatutDeSaisie.FINALISEE);
        assertThat(saisir.provenancesDesFiches(INF, usager)).containsOnlyKeys(fiche);
        assertThat(saisir.enCours(INF, usager)).isEmpty();
    }

    @Test
    @DisplayName("une finalisation refusée laisse la saisie en cours, avec ses dernières réponses")
    void finalisationRefusee() {
        UUID identifiant = ouvrir("EVAL").saisie().identifiant();

        assertThatThrownBy(() -> saisir.finaliser(INF, usager, identifiant, Map.of("ALLERGIES", "Aucune")))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("POIDS");
        assertThat(saisies.contenu.get(identifiant).statut()).isEqualTo(StatutDeSaisie.EN_COURS);
        assertThat(saisies.contenu.get(identifiant).reponses()).containsEntry("ALLERGIES", "Aucune");

        saisir.enregistrer(INF, usager, identifiant, Map.of("POIDS", "61"));
        saisir.finaliser(INF, usager, identifiant, null);
        assertThat(saisies.fiches).singleElement().satisfies(fiche -> assertThat(fiche.reponses())
                .containsEntry("DOUBLE", "122"));
        assertThat(saisir.provenancesDesFiches(INF, usager)).isEmpty();
    }

    @Test
    @DisplayName("abandonne sans rien produire au dossier")
    void abandon() {
        UUID identifiant = ouvrir("EVAL").saisie().identifiant();

        saisir.abandonner(INF, usager, identifiant);

        assertThat(saisies.contenu.get(identifiant).statut()).isEqualTo(StatutDeSaisie.ABANDONNEE);
        assertThat(saisies.fiches).isEmpty();
        assertThat(saisir.enCours(INF, usager)).isEmpty();
    }

    @Test
    @DisplayName("refuse de reprendre une saisie dont la version n'existe plus")
    void versionDisparue() {
        UUID identifiant = ouvrir("EVAL").saisie().identifiant();
        formulaires.versions.clear();

        assertThatThrownBy(() -> saisir.reprendre(INF, usager, identifiant)).isInstanceOf(RessourceIntrouvable.class)
                .hasMessageContaining("Version introuvable");
    }

    @Test
    @DisplayName("un formulaire réservé à un autre champ d'exercice n'est pas proposé, ne s'ouvre ni ne se finalise (Devis 4.1)")
    void champDExercice() {
        UUID ouverte = ouvrir("EVAL").saisie().identifiant();
        ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur autreChamp =
                new ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur(UUID.randomUUID());
        ca.vinaitsolution.telesoin.application.exercice.ReglesDeConsignation reservee =
                new ca.vinaitsolution.telesoin.application.exercice.ReglesDeConsignation() {
                    @Override
                    public ca.vinaitsolution.telesoin.domain.exercice.RegleDeConsignation regle(
                            IdentifiantEtablissement etablissement,
                            ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation nature, String reference) {
                        return new ca.vinaitsolution.telesoin.domain.exercice.RegleDeConsignation(etablissement, nature,
                                reference, "EVAL".equals(reference) ? Set.of(autreChamp) : Set.of(), true,
                                Optional.empty());
                    }

                    @Override
                    public ca.vinaitsolution.telesoin.domain.exercice.ChampsDExercice champsDe(
                            ContexteAutorisation contexte) {
                        return ca.vinaitsolution.telesoin.domain.exercice.ChampsDExercice.aucun();
                    }
                };
        SaisirUnFormulaire restreinte = new SaisirUnFormulaire(new SaisirUnFormulaire.Ports(formulaires, saisies,
                usagers, new CatalogueDesSourcesDuDossier(List.of(dossier)),
                (contexte, lu, contexteDIntervention) -> situation, etablissement -> Clock.fixed(MAINTENANT,
                ZoneOffset.ofHours(-5))), reservee, () -> new UUID(0xA3, compteur.incrementAndGet()),
                Clock.fixed(MAINTENANT, ZoneOffset.UTC));

        assertThat(restreinte.applicables(INF, usager, "DOMICILE")).extracting(VersionQuestionnaire::code)
                .containsExactly("INF-SEULEMENT");
        assertThatThrownBy(() -> restreinte.ouvrir(INF, usager, new SaisirUnFormulaire.Ouverture(usager, "EVAL",
                "DOMICILE"))).isInstanceOf(ca.vinaitsolution.telesoin.domain.exercice.ChampDExerciceNonAutorise.class);
        assertThatThrownBy(() -> restreinte.finaliser(INF, usager, ouverte, Map.of("POIDS", "70")))
                .isInstanceOf(ca.vinaitsolution.telesoin.domain.exercice.ChampDExerciceNonAutorise.class);
        assertThat(saisies.fiches).isEmpty();
    }
}
