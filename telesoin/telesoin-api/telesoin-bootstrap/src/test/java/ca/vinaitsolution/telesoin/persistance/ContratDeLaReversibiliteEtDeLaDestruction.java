package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.donnees.AlgorithmeDeLaCle;
import ca.vinaitsolution.telesoin.domain.donnees.ChiffrementDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.CibleDeLaDestruction;
import ca.vinaitsolution.telesoin.domain.donnees.CleDuDestinataire;
import ca.vinaitsolution.telesoin.domain.donnees.CleEnregistree;
import ca.vinaitsolution.telesoin.domain.donnees.Conservation;
import ca.vinaitsolution.telesoin.domain.donnees.Consignation;
import ca.vinaitsolution.telesoin.domain.donnees.ContenuDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.DemandeDeTransmission;
import ca.vinaitsolution.telesoin.domain.donnees.DepotClesDuDestinataire;
import ca.vinaitsolution.telesoin.domain.donnees.DepotDemandesDeTransmission;
import ca.vinaitsolution.telesoin.domain.donnees.DepotDestructions;
import ca.vinaitsolution.telesoin.domain.donnees.DepotFinsDeContrat;
import ca.vinaitsolution.telesoin.domain.donnees.DepotPaquetsDeDonnees;
import ca.vinaitsolution.telesoin.domain.donnees.Effacement;
import ca.vinaitsolution.telesoin.domain.donnees.EmpreinteDeCle;
import ca.vinaitsolution.telesoin.domain.donnees.EnTeteDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.FichierDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.FinDeContrat;
import ca.vinaitsolution.telesoin.domain.donnees.InstructionDeDestruction;
import ca.vinaitsolution.telesoin.domain.donnees.JournalDEffacement;
import ca.vinaitsolution.telesoin.domain.donnees.OperationDEffacement;
import ca.vinaitsolution.telesoin.domain.donnees.PaquetDeDonnees;
import ca.vinaitsolution.telesoin.domain.donnees.TermesDeLInstruction;
import ca.vinaitsolution.telesoin.domain.donnees.TermesDeLaDemande;
import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Contrat des ports de la réversibilité et de la destruction portés en JPA au lot h-11 (US-609-h11, ADR-0229) — clés du
 * destinataire, paquets de données, demandes de transmission, fins de contrat, instructions de destruction et journaux
 * d'effacement —, joué sur chaque SGBD, chaque appel sous la portée de l'établissement qu'il vise : chaque registre se
 * relit à l'identique; une remise s'inscrit une fois; un fait de fin de contrat déjà inscrit garde sa première version,
 * même sous des enregistrements simultanés, sans erreur; rien ne franchit l'établissement, sinon la liste de toutes les
 * instructions, réservée à l'exploitation.
 */
public interface ContratDeLaReversibiliteEtDeLaDestruction extends BaseDuContratJpa {

    /** Un instant de référence, à la microseconde : la précision des deux SGBD. */
    Instant LE = Instant.parse("2026-12-13T15:00:00.123456Z");

    ZoneId QUEBEC = ZoneId.of("America/Toronto");

    Empreinte EMPREINTE = new Empreinte("e".repeat(64));

    DepotClesDuDestinataire depotDesCles();

    DepotPaquetsDeDonnees depotDesPaquets();

    DepotDemandesDeTransmission depotDesDemandes();

    DepotFinsDeContrat depotDesFinsDeContrat();

    DepotDestructions depotDesDestructions();

    private static Consignation consignation(IdentifiantEtablissement ici, int secondes) {
        return new Consignation(UUID.randomUUID(), ici, "admin.h11", LE.plusSeconds(secondes));
    }

    private static PaquetDeDonnees paquet(IdentifiantEtablissement ici, int secondes, Optional<UUID> demande,
                                          Optional<ChiffrementDuPaquet> chiffrement) {
        return new PaquetDeDonnees(new EnTeteDuPaquet(UUID.randomUUID(), ici, LE.plusSeconds(secondes), "admin.h11"),
                new ContenuDuPaquet("049-fin-de-contrat", List.of(
                        new FichierDuPaquet("donnees/usager.csv", 3, 120, new Empreinte("a".repeat(64))),
                        new FichierDuPaquet("manifeste.json", 0, 80, new Empreinte("b".repeat(64)))),
                        new Empreinte(Integer.toHexString(secondes + 16).repeat(64).substring(0, 64)), 4096),
                demande, chiffrement);
    }

    private static CleEnregistree cle(IdentifiantEtablissement ici, AlgorithmeDeLaCle algorithme, int bits,
                                      int secondes) {
        return new CleEnregistree(ici, new CleDuDestinataire(new EmpreinteDeCle(
                "0123456789ABCDEF0123456789ABCDEF0123456" + secondes % 10), algorithme, bits,
                "-----BEGIN PGP PUBLIC KEY BLOCK-----\n" + secondes + "\n-----END PGP PUBLIC KEY BLOCK-----"),
                "admin.h11", LE.plusSeconds(secondes));
    }

    @Test
    @DisplayName("clés du destinataire : la plus récente est en vigueur, les précédentes restent; aucune ailleurs")
    default void clesDuDestinataire() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        DepotClesDuDestinataire depot = sousLaPortee(DepotClesDuDestinataire.class, depotDesCles());
        assertThat(depot.enVigueur(ici)).isEmpty();
        CleEnregistree premiere = cle(ici, AlgorithmeDeLaCle.RSA, 4096, 0);
        CleEnregistree seconde = cle(ici, AlgorithmeDeLaCle.ECDH, 384, 61);

        depot.enregistrer(seconde);
        depot.enregistrer(premiere);

        assertThat(depot.enVigueur(ici)).contains(seconde);
        assertThat(depot.enVigueur(ailleurs)).isEmpty();
    }

    @Test
    @DisplayName("demandes et paquets : la demande se relit, puis sa remise par le paquet qui y répond, une fois")
    default void demandesEtPaquets() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        DepotDemandesDeTransmission demandes = sousLaPortee(DepotDemandesDeTransmission.class, depotDesDemandes());
        DepotPaquetsDeDonnees paquets = sousLaPortee(DepotPaquetsDeDonnees.class, depotDesPaquets());
        Clock horloge = Clock.fixed(LE, QUEBEC);
        DemandeDeTransmission ancienne = DemandeDeTransmission.consigner(consignation(ici, 0),
                new TermesDeLaDemande("Dossiers suivis en 2025", LocalDate.of(2026, 11, 2), LocalDate.of(2026, 12, 2)),
                horloge);
        DemandeDeTransmission recente = DemandeDeTransmission.consigner(consignation(ici, 10),
                new TermesDeLaDemande("Dossiers suivis en 2026", LocalDate.of(2026, 12, 10), LocalDate.of(2027, 1, 9)),
                horloge);
        demandes.enregistrer(ancienne);
        demandes.enregistrer(recente);
        assertThat(demandes.trouver(ici, recente.consignation().identifiant())).contains(recente);
        assertThat(demandes.lister(ici)).containsExactly(recente, ancienne);

        PaquetDeDonnees enClair = paquet(ici, 60, Optional.of(recente.consignation().identifiant()), Optional.empty());
        PaquetDeDonnees chiffre = paquet(ici, 120, Optional.empty(), Optional.of(new ChiffrementDuPaquet(
                new EmpreinteDeCle("0123456789ABCDEF0123456789ABCDEF01234567"), EMPREINTE, 4200)));
        paquets.enregistrer(enClair);
        paquets.enregistrer(chiffre);
        DemandeDeTransmission remise = recente.remettre(enClair.remise());
        demandes.enregistrer(remise);

        assertThat(paquets.lister(ici)).containsExactly(chiffre, enClair);
        assertThat(demandes.trouver(ici, recente.consignation().identifiant())).contains(remise);
        assertThat(demandes.lister(ici)).containsExactly(remise, ancienne);
        assertThatThrownBy(() -> demandes.enregistrer(recente.remettre(chiffre.remise())))
                .as("une demande remise n'est jamais réécrite").isInstanceOf(DataIntegrityViolationException.class);
        assertThat(demandes.trouver(ici, recente.consignation().identifiant())).contains(remise);
        assertThat(demandes.trouver(ailleurs, recente.consignation().identifiant())).isEmpty();
        assertThat(demandes.lister(ailleurs)).isEmpty();
        assertThat(paquets.lister(ailleurs)).isEmpty();
    }

    @Test
    @DisplayName("fin de contrat : engagement, remise puis accusé s'inscrivent un à un; un fait inscrit garde sa "
            + "première version, même sous des enregistrements simultanés")
    default void finDeContrat() throws Exception {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        DepotFinsDeContrat depot = sousLaPortee(DepotFinsDeContrat.class, depotDesFinsDeContrat());
        FinDeContrat engagee = FinDeContrat.engager(ici, "exploitation", Optional.of(LocalDate.of(2026, 12, 1)),
                Clock.fixed(LE, QUEBEC));
        depot.enregistrer(engagee);
        depot.enregistrer(FinDeContrat.engager(ici, "autre", Optional.empty(), Clock.fixed(LE.plusSeconds(5), QUEBEC)));
        assertThat(depot.de(ici)).contains(engagee);

        PaquetDeDonnees paquet = paquet(ici, 60, Optional.empty(), Optional.empty());
        sousLaPortee(DepotPaquetsDeDonnees.class, depotDesPaquets()).enregistrer(paquet);
        FinDeContrat remise = engagee.remettre(paquet, "Dépôt sécurisé de l'organisme", "exploitation",
                LE.plusSeconds(90));
        depot.enregistrer(remise);
        assertThat(depot.de(ici)).contains(remise);

        FinDeContrat accusee = remise.accuser(paquet.contenu().empreinte(), "Marie Tremblay",
                "Responsable des archives", LE.plusSeconds(120));
        List<Boolean> issues = PlanificationEtTerrainDuContratJpa.ensemble(() -> {
            depot.enregistrer(accusee);
            return Boolean.TRUE;
        });
        depot.enregistrer(engagee.remettre(paquet, "Autre moyen", "intrus", LE.plusSeconds(150))
                .accuser(paquet.contenu().empreinte(), "Autre", "Autre", LE.plusSeconds(180)));

        assertThat(issues).containsOnly(Boolean.TRUE);
        assertThat(depot.de(ici)).contains(accusee);
        assertThat(depot.de(ailleurs)).isEmpty();
    }

    @Test
    @DisplayName("destructions : instructions et pièces visées se relisent par établissement; toutes, sous "
            + "l'exploitation; le journal d'effacement, une fois exécutée")
    default void instructionsEtJournaux() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        DepotDestructions depot = sousLaPortee(DepotDestructions.class, depotDesDestructions());
        LocalDate recue = LocalDate.of(2026, 12, 10);
        InstructionDeDestruction ciblee = new InstructionDeDestruction(consignation(ici, 0), new TermesDeLInstruction(
                CibleDeLaDestruction.usager(UUID.randomUUID()), "Marie Côté, responsable PRP", recue,
                recue.plusDays(14)));
        UUID usager = UUID.randomUUID();
        InstructionDeDestruction pieces = new InstructionDeDestruction(consignation(ici, 60), new TermesDeLInstruction(
                CibleDeLaDestruction.piecesJointes(usager, Set.of(UUID.randomUUID(), UUID.randomUUID())),
                "Épuration des photos", recue, recue));
        InstructionDeDestruction auTerme = new InstructionDeDestruction(consignation(ailleurs, 120),
                TermesDeLInstruction.finDeContrat("Marie Côté", recue, LocalDate.of(2026, 11, 30)));
        depot.consigner(ciblee);
        depot.consigner(pieces);
        depot.consigner(auTerme);

        assertThat(depot.instruction(ici, pieces.consignation().identifiant())).contains(pieces);
        assertThat(depot.de(ici)).containsExactly(pieces, ciblee);
        assertThat(depot.de(ailleurs)).containsExactly(auTerme);
        assertThat(depot.instruction(ailleurs, ciblee.consignation().identifiant())).isEmpty();
        assertThat(cloisonnement().contourner(MotifDeContournement.EXPLOITATION, depotDesDestructions()::toutes))
                .contains(auTerme, pieces, ciblee).containsSubsequence(auTerme, pieces, ciblee);
        assertThat(depot.journal(ciblee)).isEmpty();

        JournalDEffacement journal = JournalDEffacement.etablir(ciblee, "exploitation", new Effacement(List.of(
                        new OperationDEffacement("mesure", 41, EMPREINTE, 0),
                        new OperationDEffacement("usager", 1, new Empreinte("f".repeat(64)), 0)),
                List.of(new Conservation("journal_utilisation", "chaîne d'empreintes")), LE.plusSeconds(200),
                LE.plusSeconds(202)), QUEBEC).sessionsVerifiees(false);
        sous(ici, () -> {
            depotDesDestructions().inscrire(journal);
            return null;
        });

        assertThat(depot.journal(ciblee)).contains(journal);
        assertThat(depot.journal(pieces)).isEmpty();
        assertThat(sous(ailleurs, () -> depotDesDestructions().journal(ciblee))).isEmpty();
    }
}
