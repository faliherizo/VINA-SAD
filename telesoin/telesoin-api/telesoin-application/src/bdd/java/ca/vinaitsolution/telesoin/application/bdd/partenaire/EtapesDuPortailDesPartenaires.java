package ca.vinaitsolution.telesoin.application.bdd.partenaire;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.partenaire.InviterLesPartenaires;
import ca.vinaitsolution.telesoin.application.partenaire.MondeDesPartenaires;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires.VueAvis;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires.VuePartenaire;
import ca.vinaitsolution.telesoin.domain.demande.OrientationDeDemande;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partenaire.CourrierDesPartenaires;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotInvitationsAuPortail;
import ca.vinaitsolution.telesoin.domain.partenaire.InvitationAuPortail;
import ca.vinaitsolution.telesoin.domain.partenaire.Mandat;
import ca.vinaitsolution.telesoin.domain.partenaire.NatureDAvis;
import ca.vinaitsolution.telesoin.domain.partenaire.ReferentielsDesPartenaires;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Étapes de « Répertoire, portail du partenaire et suivi des mandats » (US-424, CE-01 à CE-12), sur les cas
 * d'utilisation et des doubles en mémoire (ADR-0047).
 */
public class EtapesDuPortailDesPartenaires {

    private final MondeDesPartenaires monde = new MondeDesPartenaires();
    private UUID eesad;
    private OrientationDeDemande orientation;
    private Mandat mandat;
    private List<?> lus;
    private RuntimeException refus;

    private void tenter(Runnable geste) {
        try {
            geste.run();
        } catch (RuntimeException leRefus) {
            refus = leRefus;
        }
    }

    @Quand("le pilotage inscrit le partenaire {string}")
    public void pilotageInscrit(String nom) {
        monde.repertoire.inscrire(MondeDesPartenaires.pilote(), monde.fiche(nom, "EESAD", null, null));
    }

    @Alors("le répertoire liste {string}, actif")
    public void repertoireListe(String nom) {
        List<VuePartenaire> partenaires = monde.repertoire.lister(MondeDesPartenaires.intervenante());
        assertThat(partenaires).singleElement().satisfies(vue -> {
            assertThat(vue.fiche().nom()).isEqualTo(nom);
            assertThat(vue.fiche().statut()).isEqualTo("ACTIF");
        });
    }

    @Quand("l'intervenante inscrit le partenaire {string}")
    public void intervenanteInscrit(String nom) {
        tenter(() -> monde.repertoire.inscrire(MondeDesPartenaires.intervenante(), monde.fiche(nom, "EESAD", null,
                null)));
    }

    @Alors("côté partenaires, le geste est refusé faute de droit")
    public void refuseFauteDeDroit() {
        assertThat(refus).isInstanceOf(AccesRefuse.class);
    }

    @Alors("côté partenaires, le geste est refusé par la règle {string}")
    public void refuseParLaRegle(String message) {
        assertThat(refus).isInstanceOf(RegleMetierViolee.class).hasMessageContaining(message);
    }

    @Alors("côté partenaires, le geste est introuvable")
    public void introuvable() {
        assertThat(refus).isInstanceOf(RessourceIntrouvable.class);
    }

    @Etantdonné("l'EÉSAD de la Côte au répertoire, avec une entente sur l'aide à domicile")
    public void avecEntente() {
        eesad = monde.partenaireAvecEntente("EÉSAD de la Côte", "EESAD");
    }

    @Etantdonné("l'EÉSAD de la Côte au répertoire, sans entente")
    public void sansEntente() {
        eesad = UUID.fromString(monde.repertoire.inscrire(MondeDesPartenaires.pilote(),
                monde.fiche("EÉSAD de la Côte", "EESAD", null, null)).partenaire().identifiant());
    }

    @Quand("l'administration lui rattache le compte d'une intervenante")
    public void rattacheUneIntervenante() {
        monde.comptes.avec(MondeDesPartenaires.compte("inf.gagnon", MondeDesPartenaires.ICI, Role.ROLE_TS_INTERVENANT));
        tenter(() -> monde.repertoire.rattacher(MondeDesPartenaires.administration(), eesad.toString(), "inf.gagnon"));
    }

    @Etantdonné("Julie rattachée à l'EÉSAD de la Côte")
    public void julieRattachee() {
        monde.rattacher(eesad, MondeDesPartenaires.JULIE);
    }

    @Etantdonné("une demande de Louise orientée vers l'EÉSAD de la Côte")
    public void demandeDeLouise() {
        orientation = monde.orienter(monde.demande(monde.louise, null), eesad);
    }

    @Etantdonné("une demande de Marc orientée vers l'EÉSAD de la Côte")
    public void demandeDeMarc() {
        orientation = monde.orienter(monde.demande(monde.marc, null), eesad);
    }

    @Etantdonné("une demande de Louise orientée vers un autre partenaire")
    public void versUnAutre() {
        UUID autre = monde.partenaireAvecEntente("Autre EÉSAD", "EESAD");
        orientation = monde.orienter(monde.demande(monde.louise, null), autre);
    }

    @Quand("Julie accepte l'orientation")
    public void julieAccepte() {
        tenter(() -> monde.portail.repondre(MondeDesPartenaires.duPartenaire(MondeDesPartenaires.JULIE),
                orientation.identifiant().toString(), "ACCEPTEE", null));
    }

    @Alors("un mandat est en cours pour l'EÉSAD de la Côte")
    public void mandatEnCours() {
        assertThat(refus).isNull();
        mandat = monde.mandats.duPartenaire(MondeDesPartenaires.pilote(), eesad).getFirst();
        assertThat(mandat.estEnCours()).isTrue();
    }

    @Alors("la demande reste à l'équipe Nord")
    public void resteALEquipe() {
        assertThat(monde.demandes.demande(MondeDesPartenaires.pilote(), mandat.demande()).orElseThrow().equipe())
                .isEqualTo(MondeDesPartenaires.NORD);
    }

    @Quand("Julie ouvre son portail")
    public void ouvreSonPortail() {
        lus = monde.portail.consulter(MondeDesPartenaires.duPartenaire(MondeDesPartenaires.JULIE)).orientations();
    }

    @Alors("la demande orientée y paraît sans le nom de l'usager")
    public void sansLeNom() {
        assertThat(lus).singleElement().satisfies(recue -> assertThat(
                ((ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires.VueOrientationRecue) recue)
                        .nomUsager()).startsWith("Renseignements retenus"));
    }

    @Etantdonné("un mandat en cours de l'EÉSAD de la Côte sur la demande de Louise")
    public void unMandatEnCours() {
        avecEntente();
        julieRattachee();
        demandeDeLouise();
        julieAccepte();
        mandatEnCours();
    }

    @Quand("Julie signale un écart {string}")
    public void signaleUnEcart(String description) {
        monde.portail.signaler(MondeDesPartenaires.duPartenaire(MondeDesPartenaires.JULIE),
                mandat.identifiant().toString(),
                monde.valeur(ReferentielsDesPartenaires.NATURE_DE_SIGNALEMENT, "ECART"), description);
    }

    @Quand("l'équipe Nord prend le signalement en charge avec la suite {string}")
    public void prendEnCharge(String suite) {
        String signalement = monde.mandats.signalements(MondeDesPartenaires.pilote(), List.of(mandat.identifiant()))
                .getFirst().identifiant().toString();
        monde.avancer(Duration.ofMinutes(5));
        monde.suivi.prendreEnCharge(MondeDesPartenaires.intervenante(), signalement, suite);
    }

    @Alors("le portail de Julie l'avise {string}")
    public void avise(String nature) {
        assertThat(monde.portail.consulter(MondeDesPartenaires.duPartenaire(MondeDesPartenaires.JULIE)).avis())
                .extracting(VueAvis::nature).contains(nature);
    }

    @Quand("l'infirmière Côté, de l'équipe Sud, lit les mandats")
    public void coteLit() {
        lus = monde.suivi.mandats(MondeDesPartenaires.coteEnEquipe());
    }

    @Alors("elle n'en voit aucun")
    public void aucun() {
        assertThat(lus).isEmpty();
    }

    @Etantdonné("l'équipe Nord met fin au mandat")
    public void finDuMandat() {
        monde.suivi.terminer(MondeDesPartenaires.intervenante(), mandat.identifiant().toString(), "Service terminé");
    }

    @Quand("Julie écrit {string} sur le mandat")
    public void julieEcrit(String texte) {
        tenter(() -> monde.portail.ecrire(MondeDesPartenaires.duPartenaire(MondeDesPartenaires.JULIE),
                mandat.identifiant().toString(), texte));
    }

    /** Invitations confiées au relais, et consignées comme le ferait le dépôt (ADR-0059). */
    private final List<InvitationAuPortail> confiees = new ArrayList<>();
    private final List<InvitationAuPortail> consignees = new ArrayList<>();

    @Quand("le traitement des invitations au portail passe deux fois")
    public void invitationsPassentDeuxFois() {
        DepotsEnMemoire.Etablissements etablissements = new DepotsEnMemoire.Etablissements();
        etablissements.enregistrer(Etablissement.inscrire(MondeDesPartenaires.ICI, "CISSS", "exploitation",
                monde.maintenant()));
        CourrierDesPartenaires courrier = new CourrierDesPartenaires() {
            @Override
            public boolean estDisponible() {
                return true;
            }

            @Override
            public boolean inviter(InvitationAuPortail invitation) {
                confiees.add(invitation);
                return true;
            }
        };
        DepotInvitationsAuPortail invitations = new DepotInvitationsAuPortail() {
            @Override
            public void consigner(InvitationAuPortail invitation) {
                consignees.add(invitation);
            }

            @Override
            public Set<InvitationAuPortail.CleDAvis> signales(IdentifiantEtablissement etablissement,
                                                               UUID partenaire) {
                return consignees.stream().filter(InvitationAuPortail::remise)
                        .filter(invitation -> invitation.partenaire().equals(partenaire))
                        .flatMap(invitation -> invitation.avis().stream()).collect(Collectors.toSet());
            }
        };
        InviterLesPartenaires inviter = new InviterLesPartenaires(monde.sources, new InviterLesPartenaires.Envoi(
                etablissements, contexte -> true, courrier, invitations), monde.sourcesDesAvis);
        inviter.executer();
        inviter.executer();
    }

    @Alors("l'EÉSAD de la Côte reçoit une seule invitation, au texte neutre, qui signale la nouvelle demande")
    public void uneSeuleInvitation() {
        assertThat(confiees).singleElement().satisfies(invitation -> {
            assertThat(invitation.partenaire()).isEqualTo(eesad);
            assertThat(invitation.destinataire()).isEqualTo("accueil@eesad.ca");
            assertThat(invitation.avis()).extracting(InvitationAuPortail.CleDAvis::nature)
                    .contains(NatureDAvis.NOUVELLE_DEMANDE);
        });
        assertThat(InvitationAuPortail.MESSAGE).doesNotContain("Louise").doesNotContain("Tremblay");
    }

    @Alors("aucune invitation au portail ne part")
    public void aucuneInvitation() {
        assertThat(confiees).isEmpty();
        assertThat(consignees).isEmpty();
    }
}
