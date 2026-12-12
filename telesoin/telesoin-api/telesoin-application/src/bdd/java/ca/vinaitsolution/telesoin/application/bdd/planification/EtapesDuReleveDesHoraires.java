package ca.vinaitsolution.telesoin.application.bdd.planification;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.FicheUsagerEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.doubles.ReleveEnMemoire;
import ca.vinaitsolution.telesoin.application.planification.ReglagesDuReleve;
import ca.vinaitsolution.telesoin.application.planification.ReleveDesHoraires;
import ca.vinaitsolution.telesoin.application.planification.ReleveDesHoraires.VueRendezVous;
import ca.vinaitsolution.telesoin.application.planification.ReleverLesHoraires;
import ca.vinaitsolution.telesoin.application.planification.ReleverLesHoraires.DemandeDeReleve;
import ca.vinaitsolution.telesoin.application.planification.SourcesDeLaPlanification;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.planification.AutorisationDeReleve;
import ca.vinaitsolution.telesoin.domain.planification.ReferentielsDeLaPlanification;
import ca.vinaitsolution.telesoin.domain.planification.RendezVousPlanifie;
import ca.vinaitsolution.telesoin.domain.planification.StatutAuReleve;
import ca.vinaitsolution.telesoin.domain.planification.TacheAssociee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.AdresseDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.ContenuDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.FicheUsager;
import ca.vinaitsolution.telesoin.domain.usager.ReferentielsDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Et;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Étapes de « Relever les horaires en vigueur et planifiés » (US-622, CE-01 à CE-07), sur les doubles en mémoire.
 * Aujourd'hui : vendredi 11 décembre 2026, 10 h à Québec.
 */
public class EtapesDuReleveDesHoraires {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement AILLEURS = new IdentifiantEtablissement("SQ-ES");
    private static final ZoneId QUEBEC = ZoneId.of("America/Toronto");
    private static final Instant MAINTENANT = Instant.parse("2026-12-11T15:00:00Z");

    private final ReferentielsDEssai referentiels = new ReferentielsDEssai();
    private final DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
    private final FicheUsagerEnMemoire.Fiches fiches = new FicheUsagerEnMemoire.Fiches(usagers,
            new FicheUsagerEnMemoire.Historique());
    private final ReleveEnMemoire.Horaires horaires = new ReleveEnMemoire.Horaires();
    private final ReleveEnMemoire.Taches taches = new ReleveEnMemoire.Taches();
    private ReleverLesHoraires relever;
    private IdentifiantUsager louise;
    private ReleveDesHoraires releve;
    private RuntimeException refus;

    @Etantdonné("aujourd'hui vendredi 11 décembre 2026 à 10 h, à Québec, pour le relevé")
    public void aujourdHui() {
        SourcesDeLaPlanification sources = new SourcesDeLaPlanification(null, null, null,
                referentiels.consultation(), etablissement -> Clock.fixed(MAINTENANT, QUEBEC), UUID::randomUUID, null,
                new SourcesDeLaPlanification.Dossiers(usagers, null, null, null, null));
        relever = new ReleverLesHoraires(sources, new ReleverLesHoraires.SourcesDuReleve(horaires, taches, fiches,
                ReglagesDuReleve.PAR_DEFAUT));
    }

    @Et("Louise, qui reçoit ses services au {string}, avec la tâche ouverte {string}")
    public void louise(String adresse, String tache) {
        Usager usager = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48031212"),
                "Tremblay", "Louise", LocalDate.of(1948, 3, 12), "418-555-0100", null), SourceUsager.SAISIE_MANUELLE,
                MAINTENANT, "agent");
        usagers.enregistrer(usager);
        louise = usager.identifiant();
        AdresseDeLUsager domicile = new AdresseDeLUsager(valeur(ReferentielsDeLaFiche.TYPE_D_ADRESSE, "DOMICILE"),
                adresse, Optional.empty(), "Québec", Optional.of("QC"), Optional.of("G1R2B5"), true, Optional.empty());
        fiches.contenu.put(louise, new FicheUsager(louise, ICI, 1, new ContenuDeLaFiche(Optional.empty(),
                Optional.empty(), Optional.empty(), List.of(domicile), List.of(), List.of())));
        taches.ajouter(ICI, new TacheAssociee(UUID.randomUUID(), louise, tache, MAINTENANT.plusSeconds(86_400),
                "A_FAIRE", Optional.empty()));
    }

    @Etantdonné("une visite de Louise le {string} à {string} assignée à {string} nommée {string}")
    public void visite(String jour, String heure, String intervenant, String nom) {
        horaires.ajouter(ICI, rendezVous(jour, heure, StatutAuReleve.PREVU, Optional.of(louise),
                List.of(new RendezVousPlanifie.Affectation(intervenant, Optional.of(nom)))));
    }

    @Etantdonné("une visite annulée de Louise le {string} à {string}")
    public void annulee(String jour, String heure) {
        horaires.ajouter(ICI, rendezVous(jour, heure, StatutAuReleve.ANNULE, Optional.of(louise), List.of()));
    }

    @Et("une visite d'un autre établissement le {string} à {string}")
    public void ailleurs(String jour, String heure) {
        horaires.ajouter(AILLEURS, rendezVous(jour, heure, StatutAuReleve.PREVU, Optional.empty(), List.of()));
    }

    @Quand("le client autorisé relève les horaires")
    public void relever() {
        tenter(ICI, DemandeDeReleve.ORDINAIRE);
    }

    @Quand("le client autorisé relève la page {int} par pages de {int}")
    public void page(int page, int taille) {
        tenter(ICI, new DemandeDeReleve(null, null, page - 1, taille));
    }

    @Quand("le client autorisé relève du {string} au {string}")
    public void fenetre(String du, String au) {
        tenter(ICI, new DemandeDeReleve(LocalDate.parse(du), LocalDate.parse(au), null, null));
    }

    @Quand("un client autorisé par un autre établissement relève les horaires")
    public void autreEtablissement() {
        tenter(AILLEURS, DemandeDeReleve.ORDINAIRE);
    }

    @Alors("le relevé compte {int} rendez-vous")
    public void compte(int nombre) {
        assertThat(releve.rendezVous()).hasSize(nombre);
    }

    @Alors("le relevé couvre du {string} au {string}")
    public void couvre(String du, String au) {
        assertThat(releve.fenetre()).isEqualTo(new ReleveDesHoraires.Fenetre(du, au));
    }

    @Alors("le rendez-vous relevé {int} est le {string} de {string} à {string}, statut {string}")
    public void rendezVous(int rang, String jour, String debut, String fin, String statut) {
        VueRendezVous vue = releve.rendezVous().get(rang - 1);
        assertThat(List.of(vue.date(), vue.debut(), vue.fin(), vue.statut())).containsExactly(jour, debut, fin, statut);
    }

    @Et("le rendez-vous relevé {int} est affecté à {string} nommée {string}")
    public void affecte(int rang, String intervenant, String nom) {
        assertThat(releve.rendezVous().get(rang - 1).affectations())
                .containsExactly(new ReleveDesHoraires.VueAffectation(intervenant, nom));
    }

    @Et("le rendez-vous relevé {int} a pour adresse {string}")
    public void adresse(int rang, String adresse) {
        assertThat(releve.rendezVous().get(rang - 1).usager().adresse().enClair()).isEqualTo(adresse);
    }

    @Et("le rendez-vous relevé {int} a pour tâche {string}")
    public void tache(int rang, String libelle) {
        assertThat(releve.rendezVous().get(rang - 1).taches()).extracting(ReleveDesHoraires.VueTache::libelle)
                .containsExactly(libelle);
    }

    @Et("une page suivante reste à relever")
    public void suivante() {
        assertThat(releve.page().suivante()).isTrue();
    }

    @Et("aucune page ne reste à relever")
    public void derniere() {
        assertThat(releve.page().suivante()).isFalse();
    }

    @Alors("le relevé est refusé faute d'accès")
    public void refuseFauteDAcces() {
        assertThat(refus).isInstanceOf(AccesRefuse.class);
    }

    @Alors("le relevé est refusé : {string}")
    public void refuse(String motif) {
        assertThat(refus).isInstanceOf(RegleMetierViolee.class).hasMessageContaining(motif);
    }

    private void tenter(IdentifiantEtablissement autorisePar, DemandeDeReleve demande) {
        try {
            releve = relever.relever(ContexteAutorisation.systeme(ICI), new AutorisationDeReleve(autorisePar,
                    "releve-capitale"), demande);
        } catch (AccesRefuse | RegleMetierViolee refuse) {
            refus = refuse;
        }
    }

    private RendezVousPlanifie rendezVous(String jour, String heure, StatutAuReleve statut,
                                          Optional<IdentifiantUsager> usager,
                                          List<RendezVousPlanifie.Affectation> affectations) {
        LocalDate date = LocalDate.parse(jour);
        Instant debut = date.atTime(LocalTime.parse(heure)).atZone(QUEBEC).toInstant();
        return new RendezVousPlanifie(UUID.randomUUID(), UUID.randomUUID(), date, debut, debut.plusSeconds(45 * 60),
                statut, new RendezVousPlanifie.Equipe(new IdentifiantEquipe(UUID.randomUUID()), "Secteur Nord"),
                usager, new RendezVousPlanifie.Prestation(valeur(ReferentielsDeLOrganisation.SERVICE_OFFERT,
                "SOINS_INFIRMIERS"), valeur(ReferentielsDeLaPlanification.MODE, "VISITE_A_DOMICILE"),
                "12, rue des Érables"), affectations);
    }

    private IdentifiantValeur valeur(String type, String code) {
        return new IdentifiantValeur(referentiels.valeur(ICI, type, code));
    }
}
