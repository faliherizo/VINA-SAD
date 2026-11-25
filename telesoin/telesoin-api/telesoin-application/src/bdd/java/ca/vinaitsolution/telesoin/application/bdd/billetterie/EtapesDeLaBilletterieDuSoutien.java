package ca.vinaitsolution.telesoin.application.bdd.billetterie;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.billetterie.BilletterieEnMemoire;
import ca.vinaitsolution.telesoin.application.billetterie.ConsulterLeRapportDuSoutien;
import ca.vinaitsolution.telesoin.application.billetterie.DemanderDuSoutien;
import ca.vinaitsolution.telesoin.application.billetterie.OuvrirLesDemandesDesIncidents;
import ca.vinaitsolution.telesoin.application.billetterie.PortesDeLaBilletterie;
import ca.vinaitsolution.telesoin.application.billetterie.TraiterLesDemandesDeSoutien;
import ca.vinaitsolution.telesoin.application.billetterie.VueDuBillet;
import ca.vinaitsolution.telesoin.application.billetterie.VueDuRapportDuSoutien;
import ca.vinaitsolution.telesoin.application.incident.AlerteRecue;
import ca.vinaitsolution.telesoin.application.incident.RecevoirLesAlertes;
import ca.vinaitsolution.telesoin.application.incident.RegistreDesIncidentsEnMemoire;
import ca.vinaitsolution.telesoin.domain.billetterie.CalendrierDeSoutien;
import ca.vinaitsolution.telesoin.domain.billetterie.CategorieDeDemande;
import ca.vinaitsolution.telesoin.domain.billetterie.DelaiCible;
import ca.vinaitsolution.telesoin.domain.billetterie.PrioriteDeSoutien;
import ca.vinaitsolution.telesoin.domain.billetterie.ReglesDuSoutien;
import ca.vinaitsolution.telesoin.domain.billetterie.SaisieDeLaDemande;
import ca.vinaitsolution.telesoin.domain.incident.EtatDuSignal;
import ca.vinaitsolution.telesoin.domain.incident.GraviteDIncident;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Étapes de « Billetterie du soutien » (US-457, CE-01 à CE-12; ADR-0105). */
public class EtapesDeLaBilletterieDuSoutien {

    private static final ZoneId QUEBEC = ZoneId.of("America/Toronto");
    private static final IdentifiantEtablissement CN = IdentifiantEtablissement.capitaleNationale();
    private static final String EMPREINTE = "b1b2b3b4b5b6b7b8";

    private Instant maintenant;
    private DemanderDuSoutien demander;
    private TraiterLesDemandesDeSoutien traiter;
    private ConsulterLeRapportDuSoutien rapport;
    private RecevoirLesAlertes recevoir;
    private VueDuBillet derniere;
    private AlerteRecue derniereAlerte;

    private static Instant auQuebec(String quand) {
        return LocalDateTime.parse(quand).atZone(QUEBEC).toInstant();
    }

    private static DelaiCible delai(String notation) {
        return DelaiCible.depuisLaNotation(notation).orElseThrow();
    }

    private static ContexteAutorisation personne(String qui, Role role) {
        return new ContexteAutorisation(qui, CN, Set.of(), EnumSet.of(role));
    }

    private static ContexteAutorisation soutien() {
        return personne("soutien.a", Role.ROLE_TS_SUPER_ADMIN);
    }

    @Etantdonné("la billetterie vide, aux cibles du Contrat")
    public void billetterieVide() {
        EnumMap<PrioriteDeSoutien, DelaiCible> reponses = new EnumMap<>(PrioriteDeSoutien.class);
        EnumMap<PrioriteDeSoutien, DelaiCible> resolutions = new EnumMap<>(PrioriteDeSoutien.class);
        for (PrioriteDeSoutien urgence : List.of(PrioriteDeSoutien.P1, PrioriteDeSoutien.P2)) {
            reponses.put(urgence, delai("reception:PT30M/PT3H"));
            resolutions.put(urgence, delai("horloge:PT3H"));
        }
        reponses.put(PrioriteDeSoutien.P3, delai("ouvrables:PT12H"));
        resolutions.put(PrioriteDeSoutien.P3, delai("ouvrables:PT12H"));
        ReglesDuSoutien regles = new ReglesDuSoutien(new CalendrierDeSoutien(QUEBEC, LocalTime.of(8, 0),
                LocalTime.of(17, 0), Set.of(LocalDate.of(2026, 12, 25))), Optional.of(delai("ouvrables:PT2H")),
                reponses, resolutions, Optional.empty());
        BilletterieEnMemoire billetterie = new BilletterieEnMemoire();
        Clock horloge = new Clock() {
            @Override
            public ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return maintenant;
            }
        };
        PortesDeLaBilletterie portes = new PortesDeLaBilletterie(billetterie, billetterie, regles, horloge,
                UUID::randomUUID);
        demander = new DemanderDuSoutien(portes);
        traiter = new TraiterLesDemandesDeSoutien(portes);
        rapport = new ConsulterLeRapportDuSoutien(portes);
        recevoir = new RecevoirLesAlertes(new RegistreDesIncidentsEnMemoire(), horloge,
                new OuvrirLesDemandesDesIncidents(portes));
    }

    @Quand("{string} ouvre une demande le {string}")
    public void ouvre(String qui, String quand) {
        maintenant = auQuebec(quand);
        derniere = demander.ouvrir(personne(qui, Role.ROLE_TS_INTERVENANT), new SaisieDeLaDemande(
                CategorieDeDemande.ANOMALIE, "Agenda vide", "L'agenda de l'équipe ne s'affiche plus.",
                PrioriteDeSoutien.P2));
    }

    @Quand("le soutien la qualifie {string} le {string}")
    public void qualifie(String priorite, String quand) {
        maintenant = auQuebec(quand);
        derniere = traiter.qualifier(soutien(), derniere.identifiant(), PrioriteDeSoutien.valueOf(priorite));
    }

    @Quand("le soutien la prend en charge le {string}")
    public void prend(String quand) {
        maintenant = auQuebec(quand);
        derniere = traiter.prendreEnCharge(soutien(), derniere.identifiant());
    }

    @Quand("le soutien la résout le {string}")
    public void resout(String quand) {
        maintenant = auQuebec(quand);
        derniere = traiter.resoudre(soutien(), derniere.identifiant(), "Index de l'agenda reconstruit.");
    }

    @Quand("le soutien écrit la note interne {string} le {string}")
    public void noteInterne(String texte, String quand) {
        maintenant = auQuebec(quand);
        traiter.commenter(soutien(), derniere.identifiant(), new TraiterLesDemandesDeSoutien.Commentaire(texte, true));
    }

    @Quand("le soutien écrit le commentaire {string} le {string}")
    public void commentaire(String texte, String quand) {
        maintenant = auQuebec(quand);
        traiter.commenter(soutien(), derniere.identifiant(), new TraiterLesDemandesDeSoutien.Commentaire(texte, false));
    }

    @Quand("{string} la rouvre le {string} parce que {string}")
    public void rouvre(String qui, String quand, String motif) {
        maintenant = auQuebec(quand);
        derniere = demander.rouvrir(personne(qui, Role.ROLE_TS_INTERVENANT), derniere.identifiant(), motif);
    }

    @Quand("{string} la ferme le {string}")
    public void ferme(String qui, String quand) {
        maintenant = auQuebec(quand);
        derniere = demander.fermer(personne(qui, Role.ROLE_TS_INTERVENANT), derniere.identifiant());
    }

    @Quand("la supervision annonce une alerte {string} déclenchée le {string}, reçue le {string}")
    public void alerte(String gravite, String debut, String recue) {
        maintenant = auQuebec(recue);
        derniereAlerte = new AlerteRecue(EMPREINTE, "TelesoinInstanceInjoignable",
                GraviteDIncident.deLEtiquette(gravite), EtatDuSignal.DECLENCHE, "Une instance ne répond plus.",
                auQuebec(debut), Optional.empty());
        recevoir.recevoir(List.of(derniereAlerte));
    }

    @Quand("la supervision annonce sa résolution le {string}")
    public void resolution(String quand) {
        maintenant = auQuebec(quand);
        recevoir.recevoir(List.of(new AlerteRecue(EMPREINTE, derniereAlerte.alerte(), derniereAlerte.gravite(),
                EtatDuSignal.RESOLU, derniereAlerte.resume(), derniereAlerte.debutA(), Optional.of(maintenant))));
    }

    @Alors("la demande porte le numéro {string}, à l'état {string}")
    public void numero(String numero, String etat) {
        assertThat(derniere.numero()).isEqualTo(numero);
        assertThat(derniere.etat().name()).isEqualTo(etat);
    }

    @Alors("sa prise en charge est attendue le {string}")
    public void echeanceDePrise(String quand) {
        assertThat(derniere.priseEnCharge().limite()).isEqualTo(auQuebec(quand));
    }

    @Alors("la prise en charge est {string}, en {long} minutes")
    public void prise(String respect, long minutes) {
        assertThat(derniere.priseEnCharge().respect().name()).isEqualTo(respect);
        assertThat(derniere.priseEnCharge().delaiReelMinutes()).isEqualTo(minutes);
    }

    @Alors("sa résolution est attendue le {string}")
    public void echeanceDeResolution(String quand) {
        assertThat(derniere.resolution().limite()).isEqualTo(auQuebec(quand));
    }

    @Alors("la résolution est {string}")
    public void resolutionJugee(String respect) {
        assertThat(derniere.resolution().respect().name()).isEqualTo(respect);
    }

    @Alors("{string} lit {string} mais pas {string}")
    public void lit(String qui, String public_, String interne) {
        List<String> textes = demander.consulter(personne(qui, Role.ROLE_TS_INTERVENANT), derniere.identifiant())
                .faits().stream().map(VueDuBillet.Fait::texte).toList();
        assertThat(textes).contains(public_).doesNotContain(interne);
    }

    @Alors("la demande est à l'état {string}")
    public void etat(String etat) {
        assertThat(derniere.etat().name()).isEqualTo(etat);
    }

    @Alors("{string} ne peut plus la commenter")
    public void plusDeCommentaire(String qui) {
        assertThatThrownBy(() -> demander.commenter(personne(qui, Role.ROLE_TS_INTERVENANT), derniere.identifiant(),
                "Encore un mot.")).isInstanceOf(RegleMetierViolee.class);
    }

    @Alors("la file du soutien compte {int} demande de la supervision, priorité {string}, catégorie {string}")
    public void fileDeLaSupervision(int nombre, String priorite, String categorie) {
        List<VueDuBillet> file = traiter.file(soutien());
        assertThat(file).hasSize(nombre).allSatisfy(vue -> {
            assertThat(vue.etablissement()).isNull();
            assertThat(vue.priorite().name()).isEqualTo(priorite);
            assertThat(vue.categorie().name()).isEqualTo(categorie);
        });
    }

    @Alors("la demande de la supervision note le rétablissement du {string} et reste à l'état {string}")
    public void retablissement(String quand, String etat) {
        VueDuBillet vue = traiter.file(soutien()).getFirst();
        assertThat(vue.incident().retabliA()).isEqualTo(auQuebec(quand));
        assertThat(vue.etat().name()).isEqualTo(etat);
    }

    @Alors("la file du soutien est vide")
    public void fileVide() {
        assertThat(traiter.file(soutien())).isEmpty();
    }

    @Alors("le rapport de novembre lu le {string} compte {int} demandes, prises en charge : {int} respectée et {int} "
            + "en cours")
    public void rapportDuMois(String quand, int demandes, int respectees, int enCours) {
        maintenant = auQuebec(quand);
        VueDuRapportDuSoutien vue = rapport.duMois(soutien(), YearMonth.of(2026, 11));
        assertThat(vue.demandes()).isEqualTo(demandes);
        assertThat(vue.priseEnCharge().respectes()).isEqualTo(respectees);
        assertThat(vue.priseEnCharge().enCours()).isEqualTo(enCours);
    }

    @Alors("le rapport donne la cible de réponse {string} « {}»")
    public void cible(String priorite, String enClair) {
        assertThat(rapport.duMois(soutien(), YearMonth.of(2026, 11)).cibles()).anySatisfy(cible -> {
            assertThat(cible.priorite().name()).isEqualTo(priorite);
            assertThat(cible.reponse()).isEqualTo(enClair.strip());
        });
    }

    @Alors("un pilote clinique ne trouve pas la demande de {string}")
    public void introuvable(String qui) {
        assertThat(derniere.demandeur()).isEqualTo(qui);
        assertThatThrownBy(() -> demander.consulter(personne("pilote", Role.ROLE_TS_PILOTAGE), derniere.identifiant()))
                .isInstanceOf(RessourceIntrouvable.class);
    }

    @Alors("un compte d'administration d'établissement est refusé à la file du soutien")
    public void refus() {
        assertThatThrownBy(() -> traiter.file(personne("admin", Role.ROLE_TS_ADMINISTRATION)))
                .isInstanceOf(AccesRefuse.class);
    }
}
