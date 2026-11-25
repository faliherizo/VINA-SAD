package ca.vinaitsolution.telesoin.application.bdd.cles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import ca.vinaitsolution.telesoin.application.cles.GererLesCles;
import ca.vinaitsolution.telesoin.application.cles.SelsAuCoffre;
import ca.vinaitsolution.telesoin.application.doubles.RegistreDesClesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.SelsEnveloppesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ServiceDeClesEnMemoire;
import ca.vinaitsolution.telesoin.domain.cles.CleDetruite;
import ca.vinaitsolution.telesoin.domain.cles.EvenementDeCle;
import ca.vinaitsolution.telesoin.domain.evaluation.Pseudonyme;
import ca.vinaitsolution.telesoin.domain.evaluation.SelDePseudonymisation;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Étapes de « Sel de pseudonymisation au coffre » (US-454, SP-01 à SP-05), sur le double en mémoire du service de
 * clés (ADR-0060, ADR-0101).
 */
public class EtapesDuSelDePseudonymisation {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantUsager RITA = new IdentifiantUsager(UUID.randomUUID());
    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2027-03-01T15:00:00Z"), ZoneOffset.UTC);

    private final ServiceDeClesEnMemoire service = new ServiceDeClesEnMemoire();
    private final RegistreDesClesEnMemoire registre = new RegistreDesClesEnMemoire();
    private final SelsEnveloppesEnMemoire depot = new SelsEnveloppesEnMemoire();
    private final GererLesCles cles = new GererLesCles(service, registre, HORLOGE, UUID::randomUUID);
    private final SelsAuCoffre sels = new SelsAuCoffre(new SelsAuCoffre.Dependances(service, depot, cles,
            new SecureRandom()), HORLOGE);
    private SelDePseudonymisation sel;
    private SelDePseudonymisation premierSel;
    private Pseudonyme remis;
    private Pseudonyme second;
    private Throwable refus;

    @Etantdonné("un établissement sans sel de pseudonymisation")
    public void vierge() {
        assertThat(depot.versions(ICI)).isEmpty();
    }

    @Etantdonné("une extraction a pseudonymisé Rita")
    @Quand("une extraction pseudonymise Rita")
    public void pseudonymiser() {
        premierSel = sels.courant(ICI);
        remis = Pseudonyme.sous(RITA, premierSel);
    }

    @Quand("une autre extraction pseudonymise Rita")
    public void pseudonymiserDeNouveau() {
        second = Pseudonyme.sous(RITA, sels.courant(ICI));
    }

    @Quand("une extraction lit le sel de l'établissement")
    public void lire() {
        refus = catchThrowable(() -> sel = sels.courant(ICI));
    }

    @Quand("l'exploitation renouvelle le sel pour le motif {string}")
    public void renouveler(String motif) {
        sels.renouveler(contexte(Role.ROLE_TS_SUPER_ADMIN), ICI, motif);
        sel = sels.courant(ICI);
    }

    @Quand("le pilotage renouvelle le sel pour le motif {string}")
    public void pilotageRenouvelle(String motif) {
        refus = catchThrowable(() -> sels.renouveler(contexte(Role.ROLE_TS_PILOTAGE), ICI, motif));
    }

    @Quand("la destruction de fin de contrat efface la clé")
    public void detruire() {
        cles.effacer(ICI, "exploitation");
    }

    @Alors("le sel est en version {int}")
    public void version(int version) {
        assertThat(sel.version()).isEqualTo(version);
    }

    @Alors("le registre des clés porte {string}")
    public void registrePorte(String libelles) {
        assertThat(libelles()).containsExactly(libelles.split(", "));
    }

    @Alors("le registre des clés se termine par {string}")
    public void registreSeTermine(String libelle) {
        assertThat(libelles().getLast()).isEqualTo(libelle);
    }

    @Alors("seule l'enveloppe du sel est conservée")
    public void enveloppe() {
        assertThat(HexFormat.of().formatHex(depot.versions(ICI).getFirst().sel().octets())).isNotEqualTo(sel.valeur());
    }

    @Alors("les deux pseudonymes de Rita sont égaux")
    public void egaux() {
        assertThat(second).isEqualTo(remis);
    }

    @Alors("le nouveau pseudonyme de Rita diffère du pseudonyme remis")
    public void differe() {
        assertThat(Pseudonyme.sous(RITA, sel)).isNotEqualTo(remis);
    }

    @Alors("le pseudonyme remis se recalcule sous la version {int}")
    public void recalcule(int version) {
        assertThat(premierSel.version()).isEqualTo(version);
        assertThat(Pseudonyme.sous(RITA, premierSel)).isEqualTo(remis);
    }

    @Alors("le renouvellement est refusé")
    public void renouvellementRefuse() {
        assertThat(refus).isInstanceOf(AccesRefuse.class);
    }

    @Alors("l'extraction est refusée : clé détruite")
    public void cleDetruite() {
        assertThat(refus).isInstanceOf(CleDetruite.class);
    }

    private List<String> libelles() {
        return registre.historique(ICI).stream().map(EvenementDeCle::nature).map(nature -> nature.libelle()).toList();
    }

    private static ContexteAutorisation contexte(Role role) {
        return new ContexteAutorisation("compte.essai", ICI, Set.of(), Set.of(role));
    }
}
