package ca.vinaitsolution.telesoin.application.bdd.interfacage;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.ContinuiteEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.FicheUsagerEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.InterfacesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReceptionICLSCEnMemoire;
import ca.vinaitsolution.telesoin.application.interfacage.RecevoirDICLSC;
import ca.vinaitsolution.telesoin.application.interfacage.SuivreLesInterfaces;
import ca.vinaitsolution.telesoin.application.interfacage.TraiterLesFaitsDICLSC;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeDAccesAuDossier;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageDInterface;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.UsagerInscrit;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.usager.ContenuDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.FicheUsager;
import ca.vinaitsolution.telesoin.domain.usager.IdentifiantSource;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

/** Étapes de « Réception depuis I-CLSC » (US-467, CE-01 à CE-06), sur doubles en mémoire (ADR-0112). */
public class EtapesDeLaReceptionICLSC {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-03-01T15:00:00Z");
    private static final IdentifiantValeur ICLSC = new IdentifiantValeur(UUID.randomUUID());
    private static final ContexteAutorisation PILOTE = new ContexteAutorisation("pil.roy", ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_PILOTAGE));
    private static final String NAM_PAUL = "GAGP48531216";

    private final ReceptionICLSCEnMemoire.Depot depot = new ReceptionICLSCEnMemoire.Depot();
    private final ReceptionICLSCEnMemoire.Faits faits = new ReceptionICLSCEnMemoire.Faits();
    private final InterfacesEnMemoire.Messages journal = new InterfacesEnMemoire.Messages();
    private final DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
    private final FicheUsagerEnMemoire.Fiches fiches = new FicheUsagerEnMemoire.Fiches(usagers,
            new FicheUsagerEnMemoire.Historique());
    private final Clock horloge = Clock.fixed(MAINTENANT, ZoneId.of("America/Toronto"));
    private final ValeurDeReferentiel systeme = new ValeurDeReferentiel(ICLSC, ICI, "systeme-source", "ICLSC",
            Libelles.francais("I-CLSC"), 1, true, null, new TreeMap<>(), null);
    private final RecevoirDICLSC recevoir = new RecevoirDICLSC(new RecevoirDICLSC.Entrees(depot, journal,
            new InterfacesEnMemoire.Chiffrement(), new ContinuiteEnMemoire.Transaction()),
            new RecevoirDICLSC.Registres(faits, fiches, usagers, etablissement -> List.of(systeme)), horloge,
            UUID::randomUUID);
    private final SuivreLesInterfaces suivre = new SuivreLesInterfaces(new SuivreLesInterfaces.Sources(journal,
            new InterfacesEnMemoire.Chiffrement(), List.of(), etablissement -> 24L, Map.of(RecevoirDICLSC.FLUX,
            recevoir)), null, horloge);
    private final TraiterLesFaitsDICLSC traiter = new TraiterLesFaitsDICLSC(new TraiterLesFaitsDICLSC.Sources(faits,
            usagers, fiches, new PorteeDAccesAuDossier() {
                @Override
                public UsagerInscrit exigerLEcriture(ContexteAutorisation contexte, String permission,
                                                     IdentifiantUsager usager) {
                    exiger(contexte, permission, usager);
                    // Ces essais ne portent pas sur l'établissement de l'usager (C-2026-006) : tout usager y est inscrit.
                    return UsagerInscrit.exiger(contexte, usager, (session, vise) -> true);
                }

                @Override
                public void exigerLAcces(ContexteAutorisation contexte, IdentifiantUsager usager,
                                         AccesAuDossier.Action action) {
                    // Le pilote voit tout l'établissement : la portée d'équipe a ses propres essais.
                }

                @Override
                public void exiger(ContexteAutorisation contexte, String permission, IdentifiantUsager usager) {
                    // Idem.
                }
            }, new ContinuiteEnMemoire.Transaction()), recevoir, horloge);
    private RuntimeException refus;

    @Etantdonné("Louise porte à sa fiche l'identifiant I-CLSC {string}")
    public void louise(String identifiant) {
        porter(inscrire("TREL48531216", "Louise"), identifiant);
    }

    @Etantdonné("I-CLSC dépose le lot {string} : {string} et {string} pour {string}")
    public void lot(String numero, String premiere, String seconde, String identifiant) {
        depot.deposer(numero + ".tsi", ReceptionICLSCEnMemoire.lot(numero, ICI.code(),
                fait(numero + "-1", premiere, identifiant, ""), fait(numero + "-2", seconde, identifiant, "")));
    }

    @Etantdonné("I-CLSC dépose le lot altéré {string}")
    public void altere(String numero) {
        depot.deposer(numero + ".tsi", ReceptionICLSCEnMemoire.lot(numero, ICI.code(),
                fait(numero + "-1", "DEMANDE", "ICLSC-77", "")).replace("|DEMANDE|", "|STATUT|"));
    }

    @Etantdonné("I-CLSC dépose l'identifiant {string} pour le NAM de Paul")
    public void identifiant(String identifiant) {
        inscrire(NAM_PAUL, "Paul");
        depot.deposer("L-4.tsi", ReceptionICLSCEnMemoire.lot("L-4", ICI.code(),
                fait("L-4-1", "IDENTIFIANT", identifiant, NAM_PAUL)));
    }

    @Quand("la réception d'I-CLSC passe")
    public void passe() {
        recevoir.executer(ICI, java.util.Set.of(ICI));
    }

    @Quand("Paul porte l'identifiant I-CLSC {string} et le pilote reprend le lot {string}")
    public void reprend(String identifiant, String numero) {
        porter(inscrire(NAM_PAUL, "Paul"), identifiant);
        suivre.reprendre(PILOTE, message(numero).identifiant());
    }

    @Quand("le pilote accepte le fait reçu")
    public void accepte() {
        traiter.accepter(PILOTE, faits.faits.keySet().iterator().next(), null);
    }

    @Quand("le pilote écarte le premier fait reçu sans motif")
    public void ecarteSansMotif() {
        try {
            traiter.ecarter(PILOTE, faits.faits.keySet().iterator().next(), " ");
        } catch (RegleMetierViolee refusee) {
            refus = refusee;
        }
    }

    @Alors("le lot {string} est {string}")
    public void statut(String numero, String statut) {
        assertThat(message(numero).statut().name()).isEqualTo(statut);
    }

    @Alors("le lot {string} compte {int} doublon")
    public void doublon(String numero, int nombre) {
        assertThat(message(numero).doublons()).isEqualTo(nombre);
    }

    @Alors("{int} fait(s) reçu(s) d'I-CLSC attend(ent) la décision de l'équipe")
    public void aDecider(int nombre) {
        assertThat(traiter.faits(PILOTE, true)).hasSize(nombre);
    }

    @Alors("le fichier du lot {string} est classé")
    public void classe(String numero) {
        assertThat(depot.classes).contains(numero + ".tsi");
        assertThat(depot.fichiers).isEmpty();
    }

    @Alors("la fiche de Paul porte l'identifiant I-CLSC {string}")
    public void porte(String identifiant) {
        assertThat(fiches.porteurDeLIdentifiant(PILOTE, new IdentifiantSource(ICLSC, identifiant)))
                .contains(usagers.parNam(PILOTE, new NumeroAssuranceMaladie(NAM_PAUL)).orElseThrow().identifiant());
    }

    @Alors("côté I-CLSC, le geste est refusé par la règle {string}")
    public void refuse(String extrait) {
        assertThat(refus).isInstanceOf(RegleMetierViolee.class).hasMessageContaining(extrait);
    }

    private static String fait(String cle, String nature, String identifiant, String detail) {
        return String.join("|", "FA", nature, cle, identifiant, "D-" + cle, "2027-02-28T14:00:00Z", "SAD-01", detail);
    }

    private IdentifiantUsager inscrire(String nam, String prenom) {
        return usagers.parNam(PILOTE, new NumeroAssuranceMaladie(nam)).map(Usager::identifiant).orElseGet(() -> {
            Usager usager = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie(nam), "Tremblay",
                    prenom, LocalDate.of(1948, 3, 12), null, null), SourceUsager.SAISIE_MANUELLE, MAINTENANT, "essai");
            usagers.enregistrer(usager);
            return usager.identifiant();
        });
    }

    private void porter(IdentifiantUsager usager, String identifiant) {
        FicheUsager fiche = FicheUsager.vierge(usager, ICI);
        ContenuDeLaFiche contenu = fiche.contenu();
        fiche.reviser(0, new ContenuDeLaFiche(contenu.numeroDeDossier(), contenu.langue(), contenu.preferences(),
                        contenu.adresses(), contenu.personnesRessources(),
                        List.of(new IdentifiantSource(ICLSC, identifiant))), valeur -> "I-CLSC", "essai", MAINTENANT)
                .ifPresent(fiches::enregistrer);
    }

    private MessageDInterface message(String numero) {
        return journal.messages.values().stream()
                .filter(message -> message.provenance().identifiantDeMessage().equals(numero)).findFirst()
                .orElseThrow();
    }
}
