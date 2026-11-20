package ca.vinaitsolution.telesoin.domain.bdd.partenaire;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partenaire.Coordonnees;
import ca.vinaitsolution.telesoin.domain.partenaire.EntenteDePartenariat;
import ca.vinaitsolution.telesoin.domain.partenaire.FicheDuPartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.FilDesAvis;
import ca.vinaitsolution.telesoin.domain.partenaire.Mandat;
import ca.vinaitsolution.telesoin.domain.partenaire.NatureDAvis;
import ca.vinaitsolution.telesoin.domain.partenaire.Partenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.Responsable;
import ca.vinaitsolution.telesoin.domain.partenaire.Signalement;
import ca.vinaitsolution.telesoin.domain.partenaire.StatutDuPartenaire;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.servicerendu.MandatsDesPartenaires.MandatConfie;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Étapes de « Répertoire des partenaires, mandat et avis du portail » (US-424, CE-01 à CE-09), sur le domaine
 * seul. Instants fixes : le domaine reçoit le temps, il ne le lit pas.
 */
public class EtapesDesPartenaires {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("ESSAI");
    private static final IdentifiantValeur EESAD = new IdentifiantValeur(new UUID(1, 1));
    private static final IdentifiantValeur AIDE = new IdentifiantValeur(new UUID(2, 1));
    private static final IdentifiantEquipe EQUIPE = new IdentifiantEquipe(new UUID(3, 1));
    private static final IdentifiantUsager USAGER = new IdentifiantUsager(new UUID(4, 1));
    private static final UUID DEMANDE = new UUID(5, 1);
    private static final Instant MAINTENANT = Instant.parse("2027-03-01T15:00:00Z");
    private static final Coordonnees TELEPHONE = new Coordonnees(null, "418-555-0101", null);

    private FicheDuPartenaire fiche;
    private Partenaire partenaire;
    private EntenteDePartenariat entente;
    private Mandat mandat;
    private Signalement signalement;
    private MandatConfie confie;
    private final FilDesAvis fil = new FilDesAvis(MAINTENANT);
    private List<FilDesAvis.Avis> avis;
    private boolean reponse;
    private RuntimeException refus;

    private static FicheDuPartenaire decrire(String nom, StatutDuPartenaire statut, String motif) {
        return new FicheDuPartenaire(nom, EESAD, TELEPHONE, Set.of("GASPE"), Set.of(AIDE), Optional.empty(),
                List.of(new Responsable("Julie Cyr", null, TELEPHONE)), statut, motif);
    }

    private void tenter(Runnable geste) {
        try {
            geste.run();
        } catch (RuntimeException leRefus) {
            refus = leRefus;
        }
    }

    @Quand("le partenaire {string} est décrit avec un téléphone, le territoire {string}, un service et un responsable")
    public void decrit(String nom, String territoire) {
        fiche = new FicheDuPartenaire(nom, EESAD, TELEPHONE, Set.of(territoire), Set.of(AIDE), Optional.empty(),
                List.of(new Responsable("Julie Cyr", "Directrice", TELEPHONE)), StatutDuPartenaire.ACTIF, null);
    }

    @Alors("la fiche du partenaire est acceptée et active")
    public void ficheAcceptee() {
        assertThat(fiche.estActif()).isTrue();
        assertThat(fiche.offre(AIDE)).isTrue();
    }

    @Quand("le partenaire {string} est décrit suspendu sans motif")
    public void suspenduSansMotif(String nom) {
        tenter(() -> decrire(nom, StatutDuPartenaire.SUSPENDU, null));
    }

    @Alors("la règle du partenaire refuse avec le message {string}")
    public void refuse(String message) {
        assertThat(refus).isNotNull().hasMessageContaining(message);
    }

    @Etantdonné("le partenaire {string} inscrit au répertoire")
    public void inscrit(String nom) {
        partenaire = Partenaire.inscrire(new UUID(6, 1), ICI, decrire(nom, StatutDuPartenaire.ACTIF, null), "pilote",
                MAINTENANT);
    }

    @Quand("sa fiche est modifiée sans rien changer")
    public void sansRienChanger() {
        tenter(() -> partenaire.modifier(partenaire.fiche(), "pilote", MAINTENANT));
    }

    @Quand("il est suspendu pour le motif {string}")
    public void suspendu(String motif) {
        partenaire.modifier(decrire(partenaire.fiche().nom(), StatutDuPartenaire.SUSPENDU, motif), "pilote",
                MAINTENANT.plusSeconds(60));
    }

    @Alors("le partenaire a {int} versions et n'est plus actif")
    public void versions(int nombre) {
        assertThat(partenaire.versions()).hasSize(nombre);
        assertThat(partenaire.estActif()).isFalse();
    }

    @Etantdonné("une entente du {string} au {string} sur l'aide à domicile")
    public void entente(String debut, String fin) {
        entente = new EntenteDePartenariat(new UUID(7, 1), new UUID(6, 1), ICI, "C-2027", Set.of(AIDE),
                LocalDate.parse(debut), Optional.of(LocalDate.parse(fin)), "pilote", MAINTENANT);
    }

    @Quand("on demande si elle couvre l'aide à domicile le {string}")
    public void couvreLe(String jour) {
        reponse = entente.couvre(AIDE, LocalDate.parse(jour));
    }

    @Alors("la réponse de l'entente est {string}")
    public void reponseDeLEntente(String attendue) {
        assertThat(reponse).isEqualTo("oui".equals(attendue));
    }

    @Etantdonné("un mandat terminé")
    public void mandatTermine() {
        mandat = new Mandat(new UUID(8, 1), ICI, new UUID(6, 1), new UUID(7, 1), new UUID(9, 1), DEMANDE, USAGER,
                EQUIPE, AIDE, "eesad.julie", MAINTENANT, Optional.empty())
                .terminer(new Mandat.Fin("inf.gagnon", MAINTENANT.plusSeconds(60), "Service terminé"));
    }

    @Quand("on exige qu'il soit en cours")
    public void exigerEnCours() {
        tenter(mandat::exigerEnCours);
    }

    @Etantdonné("un signalement déjà pris en charge")
    public void signalementPris() {
        signalement = new Signalement(new UUID(10, 1), new UUID(8, 1), AIDE, "Usager absent", "eesad.julie", MAINTENANT,
                Optional.empty()).prendreEnCharge(new Signalement.PriseEnCharge("inf.gagnon", MAINTENANT, "Appel"));
    }

    @Quand("il est pris en charge de nouveau")
    public void reprendre() {
        tenter(() -> signalement.prendreEnCharge(new Signalement.PriseEnCharge("inf.cote", MAINTENANT, "Encore")));
    }

    @Etantdonné("un mandat terminé par l'établissement il y a une heure")
    public void finRecente() {
        fil.fait(NatureDAvis.MANDAT_TERMINE, new UUID(8, 1), MAINTENANT.minus(Duration.ofHours(1)));
    }

    @Etantdonné("une demande en attente de réponse depuis {int} jours")
    public void demandeEnAttente(int jours) {
        fil.demandeEnAttente(new UUID(9, 1), MAINTENANT.minus(Duration.ofDays(jours)));
    }

    @Quand("les avis du portail sont composés")
    public void composer() {
        avis = fil.avis();
    }

    @Alors("les avis sont, dans l'ordre, {string} puis {string}")
    public void ordre(String premier, String second) {
        assertThat(avis).extracting(un -> un.nature().name()).containsExactly(premier, second);
    }

    @Etantdonné("un mandat confié le {string} sur une demande")
    public void confie(String jour) {
        confie = new MandatConfie(DEMANDE, EQUIPE, LocalDate.parse(jour).atStartOfDay().toInstant(ZoneOffset.UTC),
                Optional.empty());
    }

    @Quand("on demande s'il couvre une occurrence de {string} le {string}")
    public void couvreUneOccurrence(String laDemande, String jour) {
        Instant debut = LocalDate.parse(jour).atTime(14, 0).toInstant(ZoneOffset.UTC);
        UUID visee = "cette demande".equals(laDemande) ? DEMANDE : new UUID(5, 2);
        reponse = confie.couvre(new OccurrencePrevue(new UUID(11, 1), new UUID(12, 1), ICI, EQUIPE, Optional.of(USAGER),
                LocalDate.parse(jour), new Intervalle(debut, debut.plusSeconds(3600)), false, Set.of(), AIDE, "Domicile",
                Duration.ofHours(1), Optional.of(visee), Optional.empty()));
    }

    @Alors("la réponse du mandat est {string}")
    public void reponseDuMandat(String attendue) {
        assertThat(reponse).isEqualTo("oui".equals(attendue));
    }
}
