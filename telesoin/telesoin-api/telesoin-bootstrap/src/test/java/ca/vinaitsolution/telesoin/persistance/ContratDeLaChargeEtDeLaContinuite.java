package ca.vinaitsolution.telesoin.persistance;

import static ca.vinaitsolution.telesoin.persistance.DocumentationCliniqueDuContratJpa.a;
import static ca.vinaitsolution.telesoin.persistance.DocumentationCliniqueDuContratJpa.dans;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.charge.AttributionDeCas;
import ca.vinaitsolution.telesoin.domain.charge.DepotAttributionsDeCas;
import ca.vinaitsolution.telesoin.domain.charge.RoleAupresDeLUsager;
import ca.vinaitsolution.telesoin.domain.charge.Trace;
import ca.vinaitsolution.telesoin.domain.continuite.DepotContinuite;
import ca.vinaitsolution.telesoin.domain.continuite.ElementDeCharge;
import ca.vinaitsolution.telesoin.domain.continuite.Geste;
import ca.vinaitsolution.telesoin.domain.continuite.NatureDeCharge;
import ca.vinaitsolution.telesoin.domain.continuite.PerimetreDuTransfert;
import ca.vinaitsolution.telesoin.domain.continuite.Reprise;
import ca.vinaitsolution.telesoin.domain.continuite.SuspensionDesServices;
import ca.vinaitsolution.telesoin.domain.continuite.TransfertDeCharge;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.planification.MotifDeChangement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.DepotRattachementsDesUsagers;
import ca.vinaitsolution.telesoin.domain.usager.RattachementDeLUsager;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Contrat des ports de la charge et de la continuité portés en JPA au lot h-4 (US-609-h4, ADR-0229) — attributions de
 * cas, suspensions et transferts de charge, rattachements des usagers —, joué sur chaque SGBD : chaque écrit se relit à
 * l'identique, facultatifs compris; un transfert temporaire ne se rend qu'une fois; un rattachement réécrit à
 * l'identique ne s'historise pas; rien ne franchit l'établissement. Les heures autorisées rejouent leur contrat commun
 * au double en mémoire, dans les suites qui implémentent celui-ci.
 */
public interface ContratDeLaChargeEtDeLaContinuite extends HorairesEtAffectationsDuContratJpa {

    LocalDate JOUR = LocalDate.of(2026, 11, 2);

    DepotAttributionsDeCas depotDesAttributions();

    DepotContinuite depotDeLaContinuite();

    DepotRattachementsDesUsagers depotDesRattachements();

    private DepotAttributionsDeCas attributions() {
        return sousLaPortee(DepotAttributionsDeCas.class, depotDesAttributions());
    }

    private DepotContinuite continuite() {
        return sousLaPortee(DepotContinuite.class, depotDeLaContinuite());
    }

    private DepotRattachementsDesUsagers rattachements() {
        return sousLaPortee(DepotRattachementsDesUsagers.class, depotDesRattachements());
    }

    private static AttributionDeCas attribution(IdentifiantEtablissement ici, IdentifiantUsager usager,
                                                String intervenant, RoleAupresDeLUsager role, LocalDate debut,
                                                int minutes) {
        return new AttributionDeCas(UUID.randomUUID(), ici, usager, intervenant, role, debut,
                new Trace("chef.roy", a(minutes)), Optional.empty());
    }

    private static AttributionDeCas terminee(AttributionDeCas attribution, LocalDate le) {
        return new AttributionDeCas(attribution.identifiant(), attribution.etablissement(), attribution.usager(),
                attribution.intervenant(), attribution.role(), attribution.debut(), attribution.attribuee(),
                Optional.of(new AttributionDeCas.Fin(le, "Départ de l'intervenant", new Trace("chef.roy", a(90)))));
    }

    @Test
    @DisplayName("attributions de cas : relues avec leur fin et le caractère exclusif de leur rôle; actives au jour dit")
    default void attributionsDeCas() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantUsager rose = new IdentifiantUsager(UUID.randomUUID());
        IdentifiantValeur intervenantPivot = valeur(ici, "role-aupres-de-l-usager");
        attribut(intervenantPivot, "exclusif", "TRUE");
        IdentifiantValeur collaborateur = valeur(ici, "role-aupres-de-l-usager");
        attribut(collaborateur, "exclusif", "false");
        IdentifiantValeur soutien = valeur(ici, "role-aupres-de-l-usager");
        AttributionDeCas pivot = attribution(ici, rose, "inf.roy", new RoleAupresDeLUsager(intervenantPivot, true),
                JOUR.minusDays(30), 1);
        AttributionDeCas aide = attribution(ici, rose, "aux.cote", new RoleAupresDeLUsager(collaborateur, false),
                JOUR.minusDays(10), 2);
        AttributionDeCas future = attribution(ici, rose, "aux.gagnon", new RoleAupresDeLUsager(soutien, false),
                JOUR.plusDays(1), 3);
        List.of(future, aide, pivot).forEach(attributions()::attribuer);
        AttributionDeCas finie = terminee(aide, JOUR);
        attributions().terminer(finie);

        assertThat(attributions().parIdentifiant(dans(ici), aide.identifiant())).contains(finie);
        assertThat(attributions().parIdentifiant(dans(ici), UUID.randomUUID())).isEmpty();
        assertThat(attributions().deLUsager(dans(ici), rose)).containsExactly(pivot, finie, future);
        assertThat(attributions().deLUsager(dans(ici), new IdentifiantUsager(UUID.randomUUID()))).isEmpty();
        assertThat(attributions().activesLe(dans(ici), JOUR.minusDays(1))).containsExactly(pivot, finie);
        assertThat(attributions().activesLe(dans(ici), JOUR)).containsExactly(pivot);
        assertThatThrownBy(() -> attributions().terminer(terminee(aide, JOUR.plusDays(1))))
                .as("une seconde fin").isInstanceOf(DataIntegrityViolationException.class);
    }

    private static SuspensionDesServices suspension(IdentifiantEtablissement ici, IdentifiantUsager usager,
                                                    IdentifiantValeur motif, Set<IdentifiantValeur> services,
                                                    List<UUID> suspendues, int minutes) {
        return new SuspensionDesServices(UUID.randomUUID(), ici, usager, MotifDeChangement.de(motif,
                services.isEmpty() ? null : "Hospitalisation"), new SuspensionDesServices.Periode(JOUR,
                services.isEmpty() ? Optional.empty() : Optional.of(JOUR.plusDays(7))), services,
                new Geste("chef.roy", a(minutes)), Optional.empty(), suspendues, List.of());
    }

    @Test
    @DisplayName("suspensions : relues avec leurs services, leur reprise et les occurrences touchées, récentes d'abord")
    default void suspensionsDeServices() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        IdentifiantValeur motif = valeur(ici, "motif-de-changement");
        Set<IdentifiantValeur> services = Set.of(valeur(ici, "service"), valeur(ici, "service"));
        UUID lundi = occurrence(ici, JOUR);
        UUID mardi = occurrence(ici, JOUR.plusDays(1));
        SuspensionDesServices hospitalisation = suspension(ici, usager, motif, services, List.of(lundi, mardi), 1);
        SuspensionDesServices toutes = suspension(ici, usager, motif, Set.of(), List.of(), 2);
        continuite().suspendre(hospitalisation);
        continuite().suspendre(toutes);

        assertThat(continuite().suspension(dans(ici), toutes.identifiant())).contains(toutes);
        assertThat(continuite().suspension(dans(ici), UUID.randomUUID())).isEmpty();
        assertThat(continuite().suspension(dans(ici), hospitalisation.identifiant())).hasValueSatisfying(lue -> {
            assertThat(lue.services()).isEqualTo(services);
            assertThat(lue.suspendues()).containsExactlyInAnyOrder(lundi, mardi);
        });

        Reprise reprise = new Reprise(JOUR.plusDays(1), Optional.of("Retour à domicile"),
                new Geste("chef.roy", a(60)));
        SuspensionDesServices reprisee = new SuspensionDesServices(hospitalisation.identifiant(), ici, usager,
                hospitalisation.motif(), hospitalisation.periode(), services, hospitalisation.geste(),
                Optional.of(reprise), hospitalisation.suspendues(), List.of(mardi));
        continuite().reprendre(reprisee);

        assertThat(continuite().suspensionsDe(dans(ici), usager)).satisfiesExactly(
                recente -> assertThat(recente).isEqualTo(toutes),
                ancienne -> {
                    assertThat(ancienne.reprise()).contains(reprise);
                    assertThat(ancienne.suspendues()).containsExactlyInAnyOrder(lundi, mardi);
                    assertThat(ancienne.reprises()).containsExactly(mardi);
                    assertThat(ancienne.motif()).isEqualTo(hospitalisation.motif());
                    assertThat(ancienne.periode()).isEqualTo(hospitalisation.periode());
                });
        assertThat(continuite().suspensionsDe(dans(ici), new IdentifiantUsager(UUID.randomUUID()))).isEmpty();
    }

    private static TransfertDeCharge transfert(IdentifiantEtablissement ici, Optional<IdentifiantUsager> usager,
                                               IdentifiantValeur motif, List<ElementDeCharge> elements, int minutes,
                                               Optional<UUID> retourDe) {
        return new TransfertDeCharge(UUID.randomUUID(), ici, new PerimetreDuTransfert("inf.roy", "inf.cote", usager,
                JOUR, retourDe.isEmpty() ? Optional.of(JOUR.plusDays(14)) : Optional.empty()),
                MotifDeChangement.de(motif, retourDe.isEmpty() ? "Congé" : null),
                retourDe.isEmpty() ? Optional.of("Accepté") : Optional.empty(), new Geste("chef.roy", a(minutes)),
                elements, retourDe);
    }

    @Test
    @DisplayName("transferts : relus avec leurs éléments, par usager visé entier ou par élément; rendus une seule fois")
    default void transfertsDeCharge() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantUsager rose = new IdentifiantUsager(UUID.randomUUID());
        IdentifiantUsager paul = new IdentifiantUsager(UUID.randomUUID());
        IdentifiantValeur motif = valeur(ici, "motif-de-changement");
        TransfertDeCharge deRose = transfert(ici, Optional.of(rose), motif, List.of(
                new ElementDeCharge(NatureDeCharge.OCCURRENCE, UUID.randomUUID(), Optional.of(rose), "Visite",
                        Optional.empty()),
                new ElementDeCharge(NatureDeCharge.TACHE, UUID.randomUUID(), Optional.empty(), "Appel",
                        Optional.of("Tâche fermée"))), 1, Optional.empty());
        TransfertDeCharge equipe = transfert(ici, Optional.empty(), motif, List.of(
                new ElementDeCharge(NatureDeCharge.SUIVI, UUID.randomUUID(), Optional.of(paul), "Suivi de Paul",
                        Optional.empty())), 2, Optional.empty());
        continuite().transferer(deRose);
        continuite().transferer(equipe);
        TransfertDeCharge retour = transfert(ici, Optional.of(rose), motif, deRose.elements().subList(0, 1), 3,
                Optional.of(deRose.identifiant()));
        continuite().transferer(retour);

        assertThat(continuite().transfert(dans(ici), deRose.identifiant())).contains(deRose);
        assertThat(continuite().transfert(dans(ici), UUID.randomUUID())).isEmpty();
        assertThat(continuite().transferts(dans(ici), Optional.empty())).containsExactly(retour, equipe, deRose);
        assertThat(continuite().transferts(dans(ici), Optional.of(rose))).containsExactly(retour, deRose);
        assertThat(continuite().transferts(dans(ici), Optional.of(paul))).containsExactly(equipe);
        assertThat(continuite().transferts(dans(ici), Optional.of(new IdentifiantUsager(UUID.randomUUID()))))
                .isEmpty();
        assertThat(continuite().rendus(dans(ici))).containsExactly(deRose.identifiant());
        assertThatThrownBy(() -> continuite().transferer(transfert(ici, Optional.of(rose), motif,
                deRose.elements().subList(0, 1), 4, Optional.of(deRose.identifiant()))))
                .as("un second retour du même transfert").isInstanceOf(DataIntegrityViolationException.class);
        assertThat(continuite().rendus(dans(ici))).containsExactly(deRose.identifiant());
    }

    private static RattachementDeLUsager rattachement(IdentifiantEtablissement ici, IdentifiantUsager usager,
                                                      String territoire, Set<IdentifiantValeur> programmes) {
        return new RattachementDeLUsager(usager, ici, Optional.ofNullable(territoire), programmes);
    }

    @Test
    @DisplayName("rattachements : territoire et programmes remplacés, décomptés en base; une réécriture à l'identique "
            + "ne s'historise pas")
    default void rattachementsDesUsagers() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantValeur sad = valeur(ici, "programme");
        IdentifiantValeur palliatif = valeur(ici, "programme");
        IdentifiantValeur deficience = valeur(ici, "programme");
        IdentifiantUsager rose = new IdentifiantUsager(UUID.randomUUID());
        IdentifiantUsager paul = new IdentifiantUsager(UUID.randomUUID());
        IdentifiantUsager luc = new IdentifiantUsager(UUID.randomUUID());
        rattachements().enregistrer(rattachement(ici, rose, "NORD", Set.of(sad, palliatif)));
        rattachements().enregistrer(rattachement(ici, paul, "NORD", Set.of(sad)));
        rattachements().enregistrer(rattachement(ici, luc, null, Set.of(deficience)));
        long historique = changementsDeRattachement(rose.valeur());

        RattachementDeLUsager demenagee = rattachement(ici, rose, "SUD", Set.of(sad, deficience));
        rattachements().enregistrer(demenagee);
        rattachements().enregistrer(demenagee);

        assertThat(changementsDeRattachement(rose.valeur())).as("un seul changement retenu").isEqualTo(historique + 1);
        assertThat(rattachements().deCes(dans(ici), List.of(rose, luc, new IdentifiantUsager(UUID.randomUUID()))))
                .containsExactlyInAnyOrder(demenagee, rattachement(ici, luc, null, Set.of(deficience)));
        assertThat(rattachements().deCes(dans(ici), List.of())).isEmpty();
        assertThat(rattachements().usagersParTerritoire(dans(ici))).containsExactly(Map.entry("NORD", 1L),
                Map.entry("SUD", 1L));
        assertThat(rattachements().usagersParTerritoireEtProgramme(dans(ici))).containsExactly(
                Map.entry("NORD", Map.of(sad, 1L)), Map.entry("SUD", Map.of(sad, 1L, deficience, 1L)));
    }

    @Test
    @DisplayName("rien de la charge ni de la continuité ne franchit l'établissement, même en le nommant")
    default void rienNeFranchitLEtablissementDeLaCharge() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        AttributionDeCas attribution = attribution(ici, usager, "inf.roy",
                new RoleAupresDeLUsager(valeur(ici, "role-aupres-de-l-usager"), false), JOUR, 1);
        attributions().attribuer(attribution);
        IdentifiantValeur motif = valeur(ici, "motif-de-changement");
        SuspensionDesServices suspension = suspension(ici, usager, motif, Set.of(), List.of(), 1);
        continuite().suspendre(suspension);
        TransfertDeCharge transfert = transfert(ici, Optional.of(usager), motif, List.of(new ElementDeCharge(
                NatureDeCharge.DEMANDE, UUID.randomUUID(), Optional.of(usager), "Demande", Optional.empty())), 1,
                Optional.empty());
        continuite().transferer(transfert);
        continuite().transferer(transfert(ici, Optional.of(usager), motif, transfert.elements(), 2,
                Optional.of(transfert.identifiant())));
        rattachements().enregistrer(rattachement(ici, usager, "NORD", Set.of(valeur(ici, "programme"))));

        assertThat(attributions().parIdentifiant(dans(ailleurs), attribution.identifiant())).isEmpty();
        assertThat(attributions().deLUsager(dans(ailleurs), usager)).isEmpty();
        assertThat(attributions().activesLe(dans(ailleurs), JOUR)).isEmpty();
        assertThat(continuite().suspension(dans(ailleurs), suspension.identifiant())).isEmpty();
        assertThat(continuite().suspensionsDe(dans(ailleurs), usager)).isEmpty();
        assertThat(continuite().transfert(dans(ailleurs), transfert.identifiant())).isEmpty();
        assertThat(continuite().transferts(dans(ailleurs), Optional.empty())).isEmpty();
        assertThat(continuite().transferts(dans(ailleurs), Optional.of(usager))).isEmpty();
        assertThat(continuite().rendus(dans(ailleurs))).isEmpty();
        assertThat(rattachements().deCes(dans(ailleurs), List.of(usager))).isEmpty();
        assertThat(rattachements().usagersParTerritoire(dans(ailleurs))).isEmpty();
        assertThat(rattachements().usagersParTerritoireEtProgramme(dans(ailleurs))).isEmpty();
    }
}
