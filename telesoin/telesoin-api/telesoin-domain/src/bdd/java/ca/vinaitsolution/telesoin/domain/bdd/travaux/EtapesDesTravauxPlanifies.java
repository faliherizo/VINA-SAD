package ca.vinaitsolution.telesoin.domain.bdd.travaux;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import ca.vinaitsolution.telesoin.domain.partage.MotifDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.travaux.AnnonceDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.CalendrierOuvrable;
import ca.vinaitsolution.telesoin.domain.travaux.EnvironnementDesTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.EtatDeLaFenetre;
import ca.vinaitsolution.telesoin.domain.travaux.FenetreDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.PlageDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.PolitiqueDesTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.PorteeDesTravaux;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Étapes de « Travaux planifiés, préavis et plafond mensuel » (US-586, CE-01 à CE-12). Les instants sont écrits à
 * l'heure de Montréal; le domaine ne lit aucune horloge.
 */
public class EtapesDesTravauxPlanifies {

    private static final ZoneId MONTREAL = ZoneId.of("America/Toronto");
    private static final Instant ANNONCE_ANTERIEURE = Instant.parse("2026-12-01T15:00:00Z");

    private final Set<LocalDate> feries = new HashSet<>();
    private final List<FenetreDeTravaux> existantes = new ArrayList<>();
    private Instant avis;
    private Throwable refus;
    private FenetreDeTravaux fenetre;

    @Etantdonné("un avis donné le {string}, heure de Montréal")
    public void avis(String quand) {
        avis = instant(quand);
    }

    @Etantdonné("le jour férié {string}")
    public void ferie(String jour) {
        feries.add(LocalDate.parse(jour));
    }

    @Etantdonné("des travaux exclus du calcul en {string} du {string} au {string}")
    public void exclus(String environnement, String debut, String fin) {
        fenetre = FenetreDeTravaux.annoncer(UUID.randomUUID(), annonce("exclus du calcul", environnement,
                new PlageDeTravaux(instant(debut), instant(fin)), toute()), new FenetreDeTravaux.Signature("a",
                ANNONCE_ANTERIEURE));
        existantes.add(fenetre);
    }

    @Etantdonné("des travaux exclus du calcul en {string} du {string} au {string}, annulés")
    public void exclusAnnules(String environnement, String debut, String fin) {
        exclus(environnement, debut, fin);
        existantes.set(existantes.size() - 1,
                fenetre.annuler(new FenetreDeTravaux.Signature("a", ANNONCE_ANTERIEURE.plusSeconds(60))));
    }

    /** Admise, l'annonce rejoint les fenêtres existantes : le scénario peut alors lire le mois qu'elle remplit. */
    @Quand("l'exploitation annonce des travaux {string} en {string} du {string} au {string}")
    public void annoncer(String regime, String environnement, String debut, String fin) {
        refus = catchThrowable(() -> {
            AnnonceDeTravaux annonce = annonce(regime, environnement, new PlageDeTravaux(instant(debut), instant(fin)),
                    toute());
            politique().exigerAdmissible(annonce, avis, existantes);
            existantes.add(FenetreDeTravaux.annoncer(UUID.randomUUID(), annonce,
                    new FenetreDeTravaux.Signature("a", avis)));
        });
    }

    @Quand("l'exploitation annonce des travaux {string} sans établissement en {string} du {string} au {string}")
    public void annoncerSansEtablissement(String regime, String environnement, String debut, String fin) {
        refus = catchThrowable(() -> annonce(regime, environnement, new PlageDeTravaux(instant(debut), instant(fin)),
                PorteeDesTravaux.des(Set.of())));
    }

    @Quand("l'exploitation annule la fenêtre le {string}")
    public void annuler(String quand) {
        refus = catchThrowable(() -> fenetre = fenetre.annuler(new FenetreDeTravaux.Signature("a", instant(quand))));
    }

    @Alors("l'annonce est admise")
    public void admise() {
        assertThat(refus).isNull();
    }

    @Alors("l'annonce est refusée : {string}")
    @Alors("l'annulation est refusée : {string}")
    public void refusee(String cle) {
        assertThat(refus).isInstanceOf(RegleMetierViolee.class);
        assertThat(motif().cle()).isEqualTo(cle);
    }

    @Alors("le premier début admis est le {string}")
    public void premierDebutAdmis(String jour) {
        assertThat(motif().parametres()).contains(ParametreDeRefus.jour("admis", LocalDate.parse(jour)));
    }

    @Alors("la fenêtre est annulée")
    public void annulee() {
        assertThat(refus).isNull();
        assertThat(fenetre.etat()).isEqualTo(EtatDeLaFenetre.ANNULEE);
    }

    @Alors("les minutes exclues en {string} pour {string} sont {int}")
    public void minutesExclues(String environnement, String mois, int minutes) {
        assertThat(politique().exclusions(EnvironnementDesTravaux.valueOf(environnement), YearMonth.parse(mois),
                existantes).minutesExclues()).isEqualTo(minutes);
    }

    private PolitiqueDesTravaux politique() {
        return new PolitiqueDesTravaux(new CalendrierOuvrable(MONTREAL, feries));
    }

    private MotifDeRefus motif() {
        return ((RegleMetierViolee) refus).motif().orElseThrow();
    }

    private static PorteeDesTravaux toute() {
        return PorteeDesTravaux.deTouteLaPlateforme();
    }

    private static AnnonceDeTravaux annonce(String regime, String environnement, PlageDeTravaux plage,
                                            PorteeDesTravaux portee) {
        return new AnnonceDeTravaux(EnvironnementDesTravaux.valueOf(environnement), plage, portee,
                new AnnonceDeTravaux.Motif("Mise à niveau de PostgreSQL", null),
                new AnnonceDeTravaux.Regime(regime.startsWith("urgents"), regime.endsWith("exclus du calcul")));
    }

    private static Instant instant(String local) {
        return LocalDateTime.parse(local).atZone(MONTREAL).toInstant();
    }
}
