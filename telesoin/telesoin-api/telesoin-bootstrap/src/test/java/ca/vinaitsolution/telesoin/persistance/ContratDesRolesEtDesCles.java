package ca.vinaitsolution.telesoin.persistance;

import static ca.vinaitsolution.telesoin.persistance.IdentiteEtAccesDuContratJpa.neuf;
import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.cles.CleEnveloppee;
import ca.vinaitsolution.telesoin.domain.cles.DepotSelsEnveloppes;
import ca.vinaitsolution.telesoin.domain.cles.EvenementDeCle;
import ca.vinaitsolution.telesoin.domain.cles.NatureDEvenementDeCle;
import ca.vinaitsolution.telesoin.domain.cles.RegistreDesCles;
import ca.vinaitsolution.telesoin.domain.cles.SelEnveloppe;
import ca.vinaitsolution.telesoin.domain.exercice.DepotChampsDExercice;
import ca.vinaitsolution.telesoin.domain.exercice.MouvementDExercice;
import ca.vinaitsolution.telesoin.domain.identite.DepotAttributionsDeRoles;
import ca.vinaitsolution.telesoin.domain.identite.DepotIncompatibilitesDePermissions;
import ca.vinaitsolution.telesoin.domain.identite.DepotRolesDEtablissement;
import ca.vinaitsolution.telesoin.domain.identite.IdentifiantRole;
import ca.vinaitsolution.telesoin.domain.identite.IncompatibiliteDePermissions;
import ca.vinaitsolution.telesoin.domain.identite.MouvementDAttribution;
import ca.vinaitsolution.telesoin.domain.identite.PorteeDuRole;
import ca.vinaitsolution.telesoin.domain.identite.RoleDEtablissement;
import ca.vinaitsolution.telesoin.domain.identite.RolesDEtablissement;
import ca.vinaitsolution.telesoin.domain.identite.TentativeSurCompteInconnu;
import ca.vinaitsolution.telesoin.domain.identite.VersionDeRole;
import ca.vinaitsolution.telesoin.domain.partage.FenetreTemporelle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.infrastructure.journal.RegistreDesTentativesInconnues;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat des ports des rôles, des permissions et des clés portés en JPA au lot h-7 (US-609-h7, ADR-0229) — rôles et
 * leur historique en ajout seul, registre des champs d'exercice, incompatibilités de permissions, sels enveloppés,
 * registre des clés, tentatives sur compte inconnu —, joué sur chaque SGBD : chaque écrit se relit à l'identique et dans
 * son ordre; une version ou un mouvement ne s'inscrit que s'il dit quelque chose de neuf; deux créations simultanées du
 * même sel n'en gardent qu'une, sans erreur; rien ne franchit l'établissement.
 */
public interface ContratDesRolesEtDesCles extends IdentiteEtAccesDuContratJpa {

    DepotRolesDEtablissement depotDesRoles();

    DepotAttributionsDeRoles depotDesAttributions();

    DepotChampsDExercice depotDesChampsDExercice();

    DepotIncompatibilitesDePermissions depotDesIncompatibilites();

    DepotSelsEnveloppes depotDesSels();

    RegistreDesCles registreDesCles();

    RegistreDesTentativesInconnues registreDesTentatives();

    private static RoleDEtablissement role(IdentifiantEtablissement ici, IdentifiantRole id, String libelle,
                                           Set<String> permissions) {
        return new RoleDEtablissement(id, ici, "ROLE_" + id.valeur().toString().substring(0, 8).toUpperCase(Locale.ROOT), libelle,
                new TreeSet<>(permissions), true, null, false, PorteeDuRole.ETABLISSEMENT);
    }

    private static SignatureDeVersion signature(int secondes) {
        return new SignatureDeVersion("admin.h7", LE.plusSeconds(secondes));
    }

    @Test
    @DisplayName("rôles : une version par changement, aucune sinon; attributions inscrites une fois, en ordre")
    default void rolesEtLeurHistorique() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        DepotRolesDEtablissement roles = sousLaPortee(DepotRolesDEtablissement.class, depotDesRoles());
        DepotAttributionsDeRoles attributions = sousLaPortee(DepotAttributionsDeRoles.class, depotDesAttributions());
        IdentifiantRole id = new IdentifiantRole(UUID.randomUUID());
        RoleDEtablissement initial = role(ici, id, "Infirmière de liaison", Set.of("DOSSIER_LIRE"));
        RoleDEtablissement modifie = role(ici, id, "Infirmière de liaison", Set.of("DOSSIER_LIRE", "NOTE_ECRIRE"));

        roles.enregistrer(RolesDEtablissement.de(ici, List.of(initial)), signature(0));
        roles.enregistrer(RolesDEtablissement.de(ici, List.of(initial)), signature(10));
        roles.enregistrer(RolesDEtablissement.de(ici, List.of(modifie)), signature(20));

        assertThat(roles.versions(ici, id)).containsExactly(
                VersionDeRole.publier(initial, null, signature(0)),
                VersionDeRole.publier(modifie, VersionDeRole.publier(initial, null, signature(0)), signature(20)));
        assertThat(roles.versions(ailleurs, id)).isEmpty();

        attributions.attribuer(ici, "inf.roy", id, signature(30));
        attributions.attribuer(ici, "inf.roy", id, signature(40));
        attributions.attribuer(ici, "adm.bell", id, signature(50));
        attributions.retirer(ici, "inf.roy", id, signature(60));
        attributions.retirer(ici, "inf.roy", id, signature(70));

        assertThat(attributions.mouvements(ici, id)).containsExactly(
                new MouvementDAttribution(id, "inf.roy", true, signature(30)),
                new MouvementDAttribution(id, "adm.bell", true, signature(50)),
                new MouvementDAttribution(id, "inf.roy", false, signature(60)));
        assertThat(attributions.comptesAyant(ici, id)).containsExactly("adm.bell");
        assertThat(attributions.rolesDe(ici, "adm.bell")).containsExactly(id);
        assertThat(attributions.rolesDe(ici, "inf.roy")).isEmpty();
        assertThat(attributions.comptesAyant(ailleurs, id)).isEmpty();
        assertThat(attributions.mouvements(ailleurs, id)).isEmpty();
    }

    @Test
    @DisplayName("champs d'exercice : rangés dans l'ordre d'inscription, par compte, même au même instant")
    default void champsDExercice() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        IdentifiantValeur infirmiere = valeurDeReferentiel(ici, "champ-d-exercice", null);
        IdentifiantValeur inhalotherapeute = valeurDeReferentiel(ici, "champ-d-exercice", null);
        DepotChampsDExercice depot = sousLaPortee(DepotChampsDExercice.class, depotDesChampsDExercice());
        List<MouvementDExercice> inscrits = List.of(
                new MouvementDExercice(ici, "inf.roy", infirmiere, true, signature(0)),
                new MouvementDExercice(ici, "inf.roy", inhalotherapeute, true, signature(0)),
                new MouvementDExercice(ici, "inf.roy", infirmiere, false, signature(0)));
        inscrits.forEach(depot::inscrire);
        depot.inscrire(new MouvementDExercice(ici, "adm.bell", infirmiere, true, signature(5)));

        assertThat(depot.mouvements(ici, "inf.roy")).containsExactlyElementsOf(inscrits);
        assertThat(depot.mouvements(ici, "adm.bell")).hasSize(1);
        assertThat(depot.mouvements(ailleurs, "inf.roy")).isEmpty();
        assertThat(jdbcDeLApplication().queryForList("select rang from champ_d_exercice_mouvement "
                + "where etablissement = ? and compte = ? order by rang", Long.class, ici.code(), "inf.roy"))
                .containsExactly(1L, 2L, 3L);
    }

    @Test
    @DisplayName("incompatibilités : en vigueur dans l'ordre des paires; levées une fois, dans leur établissement")
    default void incompatibilitesDePermissions() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        DepotIncompatibilitesDePermissions depot = sousLaPortee(DepotIncompatibilitesDePermissions.class,
                depotDesIncompatibilites());
        IncompatibiliteDePermissions payer = new IncompatibiliteDePermissions(UUID.randomUUID(), ici, "FACTURE_PAYER",
                "FACTURE_SAISIR", "Séparation des tâches", signature(0));
        IncompatibiliteDePermissions auditer = new IncompatibiliteDePermissions(UUID.randomUUID(), ici,
                "JOURNAL_AUDITER", "ROLE_ADMINISTRER", "Contrôle indépendant", signature(1));
        depot.declarer(auditer);
        depot.declarer(payer);

        assertThat(depot.enVigueur(ici)).containsExactly(payer, auditer);
        assertThat(depot.enVigueur(ailleurs)).isEmpty();

        depot.lever(ailleurs, payer.identifiant(), signature(10));
        assertThat(depot.enVigueur(ici)).as("levée nommée depuis un autre établissement").contains(payer);
        depot.lever(ici, payer.identifiant(), new SignatureDeVersion("premier.leveur", LE.plusSeconds(20)));
        depot.lever(ici, payer.identifiant(), new SignatureDeVersion("second.leveur", LE.plusSeconds(30)));
        assertThat(depot.enVigueur(ici)).containsExactly(auditer);
        assertThat(jdbcDeLApplication().queryForObject("select levee_par from incompatibilite_permissions "
                + "where identifiant = ?", String.class, dialecte().versBase(payer.identifiant())))
                .as("la première levée fait foi").isEqualTo("premier.leveur");
    }

    @Test
    @DisplayName("sels : versions relues dans l'ordre; la première fait foi, même entre créations simultanées")
    default void selsEnveloppes() throws Exception {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        DepotSelsEnveloppes depot = sousLaPortee(DepotSelsEnveloppes.class, depotDesSels());
        SelEnveloppe premiere = new SelEnveloppe(ici, 1, new CleEnveloppee("cle-v1", new byte[] {1, 2, 3}), "systeme",
                LE);
        SelEnveloppe seconde = new SelEnveloppe(ici, 2, new CleEnveloppee("cle-v1", new byte[] {4, 5}), "exploitation",
                LE.plusSeconds(60));

        assertThat(depot.ajouterSiAbsente(premiere)).isTrue();
        assertThat(depot.ajouterSiAbsente(new SelEnveloppe(ici, 1, new CleEnveloppee("cle-v2", new byte[] {9}),
                "intrus", LE))).isFalse();
        List<Boolean> simultanees = PlanificationEtTerrainDuContratJpa.ensemble(() -> depot.ajouterSiAbsente(seconde));

        assertThat(simultanees).as("une seule création l'emporte, sans erreur").containsOnlyOnce(true)
                .hasSize(PlanificationEtTerrainDuContratJpa.FILS);
        assertThat(depot.versions(ici)).containsExactly(premiere, seconde);
        assertThat(depot.versions(ailleurs)).isEmpty();
    }

    @Test
    @DisplayName("registre des clés : historique dans l'ordre des instants, par établissement")
    default void registreDesClesEnAjoutSeul() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        RegistreDesCles registre = sousLaPortee(RegistreDesCles.class, registreDesCles());
        EvenementDeCle pivotee = new EvenementDeCle(UUID.randomUUID(), ici, NatureDEvenementDeCle.PIVOTEE, "cle/2",
                "exploitation", LE.plusSeconds(60), "Rotation annuelle");
        EvenementDeCle generee = new EvenementDeCle(UUID.randomUUID(), ici, NatureDEvenementDeCle.GENEREE, "cle/1",
                "systeme", LE, "Ouverture de l'établissement");
        EvenementDeCle detruite = new EvenementDeCle(UUID.randomUUID(), ici, NatureDEvenementDeCle.DETRUITE, null,
                "exploitation", LE.plusSeconds(120), "Fin de contrat");
        registre.consigner(pivotee);
        registre.consigner(generee);
        registre.consigner(detruite);

        assertThat(registre.historique(ici)).containsExactly(generee, pivotee, detruite);
        assertThat(registre.historique(ailleurs)).isEmpty();
    }

    @Test
    @DisplayName("tentatives sur compte inconnu : empreinte seule; période et page appliquées en base, répétitions "
            + "comptées dans la période")
    default void tentativesSurCompteInconnu() {
        RegistreDesTentativesInconnues registre = registreDesTentatives();
        Instant midi = Instant.parse("1991-01-01T12:00:00Z")
                .plus(Duration.ofDays(ThreadLocalRandom.current().nextInt(3_000)));
        String robot = neuf("robot");
        String empreinte = registre.consigner(robot, "mot-de-passe", midi);
        registre.consigner(" " + robot.toUpperCase(Locale.ROOT) + " ", "mot-de-passe", midi.minusSeconds(60));
        registre.consigner(neuf("autre"), "federation", midi.minusSeconds(120));
        registre.consigner(robot, "mot-de-passe", midi.minus(Duration.ofDays(2)));
        FenetreTemporelle jour = new FenetreTemporelle(midi.minus(Duration.ofHours(12)), midi);

        Page<TentativeSurCompteInconnu> premiere = registre.pendant(jour, new Pagination(0, 2));
        Page<TentativeSurCompteInconnu> suivante = registre.pendant(jour, new Pagination(1, 2));

        assertThat(empreinte).matches("[0-9a-f]{64}").doesNotContain("robot");
        assertThat(premiere.total()).as("ni l'ancienne, ni hors période").isEqualTo(3);
        assertThat(premiere.elements()).extracting(TentativeSurCompteInconnu::survenueA)
                .containsExactly(midi, midi.minusSeconds(60));
        assertThat(premiere.elements()).extracting(TentativeSurCompteInconnu::empreinte)
                .containsOnly(empreinte);
        assertThat(premiere.elements()).extracting(TentativeSurCompteInconnu::repetitions)
                .as("deux dans la période, non trois").containsOnly(2L);
        assertThat(suivante.elements()).singleElement().satisfies(tentative -> {
            assertThat(tentative.voie()).isEqualTo("federation");
            assertThat(tentative.repetitions()).isOne();
        });
    }
}
