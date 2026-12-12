package ca.vinaitsolution.telesoin.infrastructure.continuite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.demande.ConsulterLesDemandes;
import ca.vinaitsolution.telesoin.application.demande.GererLesDemandes;
import ca.vinaitsolution.telesoin.application.demande.VuesDesDemandes.VueDemande;
import ca.vinaitsolution.telesoin.application.demande.VuesDesDemandes.VueEquipe;
import ca.vinaitsolution.telesoin.application.organisation.VueChoix;
import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.application.tache.GererLesTaches;
import ca.vinaitsolution.telesoin.application.tache.GererLesTaches.VueTache;
import ca.vinaitsolution.telesoin.domain.continuite.ElementDeCharge;
import ca.vinaitsolution.telesoin.domain.continuite.NatureDeCharge;
import ca.vinaitsolution.telesoin.domain.continuite.PerimetreDuTransfert;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.tache.DepotTaches;
import ca.vinaitsolution.telesoin.domain.tache.EtatTache;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * Les charges que portent les autres modules dans un transfert (critère 5.12, ADR-0044) : chaque adaptateur
 * n'est offert que si son module l'est et que la personne y lit et y réassigne; il parcourt toutes les pages
 * de son module, ne retient que ce que porte l'intervenant qui part — et l'usager visé, s'il y en a un —, et
 * confie chaque élément par le cas d'utilisation du module, motif à l'appui.
 */
@DisplayName("Charges des autres modules dans un transfert (critère 5.12)")
class ChargesDesAutresModulesTest {

    private static final IdentifiantUsager LOUISE = IdentifiantUsager.de("6f1c2b8e-4d0a-4b6e-9a51-1f2d3c4b5a69");
    private static final IdentifiantUsager MARC = IdentifiantUsager.de("0b7a1c2d-3e4f-4a5b-8c6d-7e8f9a0b1c2d");
    private static final PerimetreDuTransfert EN_BLOC =
            new PerimetreDuTransfert("inf.a", "inf.b", Optional.empty(), LocalDate.of(2026, 11, 24));
    private static final PerimetreDuTransfert POUR_LOUISE =
            new PerimetreDuTransfert("inf.a", "inf.b", Optional.of(LOUISE), LocalDate.of(2026, 11, 24));

    private static ContexteAutorisation avecLesRoles(Role... roles) {
        return new ContexteAutorisation("pilote", IdentifiantEtablissement.capitaleNationale(), Set.of(),
                EnumSet.copyOf(List.of(roles)));
    }

    private static GardeDesModules modulesActifs(boolean actif) {
        GardeDesModules modules = mock(GardeDesModules.class);
        when(modules.estActif(any(), any(CleDeModule.class))).thenReturn(actif);
        return modules;
    }

    @Nested
    @DisplayName("tâches")
    class Taches {

        private final GererLesTaches taches = mock(GererLesTaches.class);

        private VueTache tache(UUID identifiant, IdentifiantUsager usager) {
            return new VueTache(identifiant.toString(), usager == null ? null : usager.toString(), "Tremblay, Louise",
                    "Rappeler la fille", Instant.parse("2026-11-25T14:00:00Z"), "inf.a", null, "A_FAIRE", "À faire",
                    "MANUELLE", "Manuelle", false, null, "pilote", Instant.parse("2026-11-20T14:00:00Z"), null,
                    List.of(), false, false);
        }

        @Test
        @DisplayName("offertes seulement si le module est actif et que la personne lit et réassigne les tâches")
        void offertes() {
            ChargeDesTaches actives = new ChargeDesTaches(taches, modulesActifs(true));

            assertThat(actives.nature()).isEqualTo(NatureDeCharge.TACHE);
            assertThat(actives.estOfferte(avecLesRoles(Role.ROLE_TS_INTERVENANT))).isTrue();
            assertThat(actives.estOfferte(avecLesRoles(Role.ROLE_TS_PILOTAGE)))
                    .as("le pilotage lit les tâches sans les réassigner").isFalse();
            assertThat(actives.estOfferte(avecLesRoles(Role.ROLE_TS_ADMINISTRATION))).isFalse();
            assertThat(new ChargeDesTaches(taches, modulesActifs(false))
                    .estOfferte(avecLesRoles(Role.ROLE_TS_INTERVENANT))).isFalse();
        }

        @Test
        @DisplayName("lit les tâches à faire et en cours de l'intervenant qui part, page après page")
        void toutesLesPages() {
            UUID premiere = UUID.randomUUID();
            UUID deuxieme = UUID.randomUUID();
            UUID enCours = UUID.randomUUID();
            ArgumentCaptor<DepotTaches.CritereTaches> criteres = ArgumentCaptor.forClass(DepotTaches.CritereTaches.class);
            when(taches.file(any(), criteres.capture(), any(Pagination.class))).thenAnswer(appel -> {
                DepotTaches.CritereTaches critere = appel.getArgument(1);
                Pagination pagination = appel.getArgument(2);
                if (critere.etat() == EtatTache.EN_COURS) {
                    return new Page<>(List.of(tache(enCours, null)), 0, pagination.taillePage(), 1);
                }
                UUID vue = pagination.numeroPage() == 0 ? premiere : deuxieme;
                return new Page<>(List.of(tache(vue, LOUISE)), pagination.numeroPage(), pagination.taillePage(),
                        Pagination.TAILLE_MAXIMALE + 1L);
            });

            List<ElementDeCharge> elements = new ChargeDesTaches(taches, modulesActifs(true))
                    .elements(avecLesRoles(Role.ROLE_TS_INTERVENANT), POUR_LOUISE);

            assertThat(elements).extracting(ElementDeCharge::identifiant).containsExactly(premiere, deuxieme, enCours);
            assertThat(elements.get(0).usager()).contains(LOUISE);
            assertThat(elements.get(2).usager()).isEmpty();
            assertThat(elements.get(0).libelle()).isEqualTo("Rappeler la fille — Tremblay, Louise, échéance "
                    + "2026-11-25T14:00:00Z");
            assertThat(elements).allMatch(ElementDeCharge::estTransferable);
            assertThat(criteres.getAllValues()).allSatisfy(critere -> {
                assertThat(critere.assigneA()).isEqualTo("inf.a");
                assertThat(critere.usager()).isEqualTo(LOUISE);
                assertThat(critere.seulementEnRetard()).isFalse();
            });
        }

        @Test
        @DisplayName("réassigne chaque tâche à l'intervenant qui reçoit, avec le motif en clair")
        void transfere() {
            UUID identifiant = UUID.randomUUID();
            ContexteAutorisation contexte = avecLesRoles(Role.ROLE_TS_INTERVENANT);
            ElementDeCharge element = new ElementDeCharge(NatureDeCharge.TACHE, identifiant, Optional.empty(), "Tâche",
                    Optional.empty());

            new ChargeDesTaches(taches, modulesActifs(true)).transferer(contexte, element, EN_BLOC, "Départ");

            verify(taches).reassigner(contexte, identifiant.toString(),
                    new GererLesTaches.Reassignation("inf.b", "Départ"));
        }
    }

    @Nested
    @DisplayName("demandes de services")
    class Demandes {

        private final ConsulterLesDemandes consulter = mock(ConsulterLesDemandes.class);
        private final GererLesDemandes gerer = mock(GererLesDemandes.class);
        private final DepotOrganisation organisation = mock(DepotOrganisation.class);
        private final UUID equipeDuSad = UUID.randomUUID();
        private final UUID equipeInactive = UUID.randomUUID();
        private final UUID equipeInconnue = UUID.randomUUID();

        private VueDemande demande(UUID identifiant, IdentifiantUsager usager, String intervenant, UUID equipe) {
            VueChoix service = new VueChoix("s", "SOINS_INFIRMIERS", "Soins infirmiers", true);
            return new VueDemande(identifiant.toString(), usager.toString(), "Tremblay, Louise", service, null, null,
                    null, null, false, "Objet", null, Instant.parse("2026-11-20T14:00:00Z"), null, false,
                    new VueEquipe(equipe.toString(), "SAD Est"), intervenant, "EN_TRAITEMENT", "En traitement",
                    "DEMANDE", List.of(), null);
        }

        private ChargeDesDemandes adaptateur(boolean actif) {
            return new ChargeDesDemandes(consulter, gerer, organisation, modulesActifs(actif));
        }

        @Test
        @DisplayName("offertes seulement si le module est actif et que la personne lit et traite les demandes")
        void offertes() {
            assertThat(adaptateur(true).nature()).isEqualTo(NatureDeCharge.DEMANDE);
            assertThat(adaptateur(true).estOfferte(avecLesRoles(Role.ROLE_TS_PILOTAGE))).isTrue();
            assertThat(adaptateur(true).estOfferte(avecLesRoles(Role.ROLE_TS_INSCRIPTION)))
                    .as("l'inscription lit sans traiter").isFalse();
            assertThat(adaptateur(true).estOfferte(avecLesRoles(Role.ROLE_TS_PARC))).isFalse();
            assertThat(adaptateur(false).estOfferte(avecLesRoles(Role.ROLE_TS_PILOTAGE))).isFalse();
        }

        @Test
        @DisplayName("ne retient que les demandes de l'intervenant qui part et de l'usager visé; l'équipe décide")
        void filtreEtEmpeche() {
            UUID passe = UUID.randomUUID();
            UUID inactive = UUID.randomUUID();
            UUID inconnue = UUID.randomUUID();
            UUID autreUsager = UUID.randomUUID();
            UUID autreIntervenant = UUID.randomUUID();
            Equipe membre = mock(Equipe.class);
            when(membre.estActive()).thenReturn(true);
            when(membre.compte("inf.b")).thenReturn(true);
            Equipe fermee = mock(Equipe.class);
            when(fermee.estActive()).thenReturn(false);
            when(organisation.equipe(any(), eq(new IdentifiantEquipe(equipeDuSad)))).thenReturn(Optional.of(membre));
            when(organisation.equipe(any(), eq(new IdentifiantEquipe(equipeInactive)))).thenReturn(Optional.of(fermee));
            when(organisation.equipe(any(), eq(new IdentifiantEquipe(equipeInconnue)))).thenReturn(Optional.empty());
            when(consulter.file(any(), eq(new ConsulterLesDemandes.FiltreDeLaFile("ASSIGNEES", null, null)),
                    any(Pagination.class))).thenAnswer(appel -> {
                Pagination pagination = appel.getArgument(2);
                List<VueDemande> vues = new ArrayList<>();
                if (pagination.numeroPage() == 0) {
                    vues.add(demande(passe, LOUISE, "inf.a", equipeDuSad));
                    vues.add(demande(autreIntervenant, LOUISE, "inf.c", equipeDuSad));
                    vues.add(demande(autreUsager, MARC, "inf.a", equipeDuSad));
                } else {
                    vues.add(demande(inactive, LOUISE, "inf.a", equipeInactive));
                    vues.add(demande(inconnue, LOUISE, "inf.a", equipeInconnue));
                }
                return new Page<>(vues, pagination.numeroPage(), pagination.taillePage(),
                        Pagination.TAILLE_MAXIMALE + 1L);
            });

            List<ElementDeCharge> pourLouise = adaptateur(true).elements(avecLesRoles(Role.ROLE_TS_PILOTAGE),
                    POUR_LOUISE);

            assertThat(pourLouise).extracting(ElementDeCharge::identifiant).containsExactly(passe, inactive, inconnue);
            assertThat(pourLouise.get(0).estTransferable()).isTrue();
            assertThat(pourLouise.get(0).libelle()).isEqualTo("Soins infirmiers — Tremblay, Louise (En traitement)");
            assertThat(pourLouise.get(1).empechement())
                    .contains("inf.b n'est pas membre de l'équipe « SAD Est » qui porte la demande.");
            assertThat(pourLouise.get(2).estTransferable()).isFalse();

            List<ElementDeCharge> enBloc = adaptateur(true).elements(avecLesRoles(Role.ROLE_TS_PILOTAGE), EN_BLOC);
            assertThat(enBloc).extracting(ElementDeCharge::identifiant)
                    .containsExactly(passe, autreUsager, inactive, inconnue);
        }

        @Test
        @DisplayName("assigne chaque demande à l'intervenant qui reçoit, avec le motif en clair")
        void transfere() {
            UUID identifiant = UUID.randomUUID();
            ContexteAutorisation contexte = avecLesRoles(Role.ROLE_TS_PILOTAGE);
            ElementDeCharge element = new ElementDeCharge(NatureDeCharge.DEMANDE, identifiant, Optional.of(LOUISE),
                    "Demande", Optional.empty());

            adaptateur(true).transferer(contexte, element, EN_BLOC, "Départ");

            verify(gerer).assigner(contexte, identifiant.toString(), "inf.b", "Départ");
        }
    }
}
