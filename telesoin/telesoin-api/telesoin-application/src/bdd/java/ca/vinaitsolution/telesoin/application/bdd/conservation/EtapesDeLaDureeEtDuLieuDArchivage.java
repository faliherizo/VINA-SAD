package ca.vinaitsolution.telesoin.application.bdd.conservation;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.conservation.ConsulterLesArchives;
import ca.vinaitsolution.telesoin.application.conservation.EpurerSelonLeCalendrier.VueEpuration;
import ca.vinaitsolution.telesoin.application.conservation.EpurerSelonLeCalendrier.VueResultat;
import ca.vinaitsolution.telesoin.application.conservation.GererLeCalendrierDeConservation.NouvelleRegle;
import ca.vinaitsolution.telesoin.application.conservation.GererLeCalendrierDeConservation.VueReglagesDArchivage;
import ca.vinaitsolution.telesoin.application.conservation.MondeDeLaConservation;
import ca.vinaitsolution.telesoin.domain.conservation.ActionALEcheance;
import ca.vinaitsolution.telesoin.domain.conservation.DossierArchive;
import ca.vinaitsolution.telesoin.domain.conservation.LieuDArchivage;
import ca.vinaitsolution.telesoin.domain.conservation.PointDeDepart;
import ca.vinaitsolution.telesoin.domain.conservation.ReglesDArchivage;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

/**
 * Étapes de « La durée et le lieu d'archivage, réglés par l'établissement » (US-529, CE-01 à CE-06), sur le monde en
 * mémoire de la conservation : vrais cas d'utilisation et vrai export du dossier, doubles des ports.
 */
public class EtapesDeLaDureeEtDuLieuDArchivage {

    private final MondeDeLaConservation monde = new MondeDeLaConservation();
    private UUID usager;
    private int mois;
    private VueEpuration epuration;
    private VueReglagesDArchivage reglages;
    private RuntimeException refus;

    @Etantdonné("un usager inscrit le {string} dont le dossier se conserve {int} mois")
    public void usager(String jour, int duree) {
        usager = monde.inscrire(LocalDate.parse(jour));
        mois = duree;
    }

    @Etantdonné("des réglages d'archivage non déclarés")
    public void nonDeclares() {
        monde.reglesDArchivage = ReglesDArchivage.nonDeclarees();
    }

    @Etantdonné("des réglages d'archivage de {int} mois, remis hors plateforme à {string}")
    public void remise(int duree, String destination) {
        monde.reglesDArchivage = new ReglesDArchivage(Optional.of(duree), false,
                Optional.of(LieuDArchivage.REMISE_HORS_PLATEFORME), Optional.of(destination));
    }

    @Etantdonné("des réglages d'archivage permanents, à l'entrepôt de la plateforme")
    public void permanents() {
        monde.reglesDArchivage = new ReglesDArchivage(Optional.empty(), true,
                Optional.of(LieuDArchivage.ENTREPOT_DE_LA_PLATEFORME), Optional.empty());
    }

    @Etantdonné("des réglages d'archivage de {int} mois vers l'entrepôt dédié {string}")
    public void dedie(int duree, String conteneur) {
        monde.reglesDArchivage = new ReglesDArchivage(Optional.of(duree), false,
                Optional.of(LieuDArchivage.ENTREPOT_D_ARCHIVES_DEDIE), Optional.of(conteneur));
    }

    @Etantdonné("la règle du dossier « archiver » consignée et proposée par {string}")
    public void consigneeEtProposee(String qui) {
        consigner();
        epuration = monde.epurer.proposer(MondeDeLaConservation.administration(qui));
    }

    @Quand("on consigne la règle du dossier « archiver »")
    public void consigner() {
        try {
            monde.calendrier.consigner(MondeDeLaConservation.administration("admin.a"), new NouvelleRegle(
                    MondeDeLaConservation.DOSSIER.id().valeur(), mois, false, PointDeDepart.INSCRIPTION,
                    LocalDate.of(2020, 1, 1), "Calendrier approuvé, règle 100-12", ActionALEcheance.ARCHIVER));
        } catch (RuntimeException refusee) {
            refus = refusee;
        }
    }

    @Quand("{string} approuve l'épuration")
    public void approuver(String qui) {
        epuration = monde.epurer.approuver(MondeDeLaConservation.administration(qui), epuration.identifiant(), null);
    }

    @Quand("on consulte le calendrier de conservation")
    public void consulter() {
        reglages = monde.calendrier.consulter(MondeDeLaConservation.administration("admin.a")).archivage();
    }

    @Alors("la règle « archiver » est refusée parce que {string}")
    public void regleRefusee(String extrait) {
        assertThat(refus).isNotNull().hasMessageContaining(extrait);
    }

    @Alors("le refus nomme {string} et {string}")
    public void refusNomme(String premier, String second) {
        assertThat(refus).hasMessageContaining(premier).hasMessageContaining(second);
    }

    @Alors("l'élément est {string} et le rapport dit {string}")
    public void echec(String issue, String extrait) {
        VueResultat resultat = epuration.rapport().resultats().getFirst();
        assertThat(resultat.issueEnClair()).isEqualTo(issue);
        assertThat(resultat.detail()).contains(extrait);
    }

    @Alors("aucun paquet n'est scellé et le dossier demeure")
    public void rienDeScelle() {
        assertThat(monde.archives).isEmpty();
        assertThat(monde.present(usager)).isTrue();
    }

    @Alors("le dossier est archivé jusqu'au jour de l'archivage plus {int} mois, remis à {string}")
    public void archive(int duree, String destination) {
        DossierArchive archive = monde.archives.getFirst();
        LocalDate jour = LocalDate.now(MondeDeLaConservation.HORLOGE);
        assertThat(archive.conditions()).hasValueSatisfying(conditions -> {
            assertThat(conditions.conserverJusquAu()).contains(jour.plusMonths(duree));
            assertThat(conditions.destination()).contains(destination);
        });
        assertThat(epuration.rapport().resultats().getFirst().detail()).contains("jusqu'au " + jour.plusMonths(duree));
    }

    @Alors("le paquet inscrit {int} mois et le lieu {string}")
    public void manifeste(int duree, String lieu) {
        byte[] paquet = monde.consulterLesArchives.telecharger(MondeDeLaConservation.administration("admin.c"),
                new IdentifiantUsager(usager)).octets();
        // Le monde en mémoire produit un paquet simplifié; le manifeste.json réel est éprouvé par
        // MentionAuManifesteTest et ProducteurDuPaquetDArchiveParLExportTest (infrastructure).
        assertThat(new String(paquet, StandardCharsets.UTF_8)).contains("conservationDeLArchive=",
                "[" + lieu + ", " + duree + " mois]");
    }

    @Alors("la liste des archives montre {string}")
    public void liste(String extrait) {
        ConsulterLesArchives.VueArchive vue = monde.consulterLesArchives
                .lister(MondeDeLaConservation.administration("admin.c")).getFirst();
        assertThat(vue.conservation().lieuEnClair()).contains(extrait);
        assertThat(vue.conservation().enClair()).contains(extrait);
    }

    @Alors("l'archive est {string}, sans échéance")
    public void permanente(String extrait) {
        assertThat(monde.archives.getFirst().conditions()).hasValueSatisfying(conditions -> {
            assertThat(conditions.conserverJusquAu()).isEmpty();
            assertThat(conditions.enClair()).startsWith(extrait);
        });
    }

    @Alors("les réglages d'archivage sont incomplets, au lieu {string}")
    public void incomplets(String lieu) {
        assertThat(reglages.completes()).isFalse();
        assertThat(reglages.lieuEnClair()).isEqualTo(lieu);
        assertThat(reglages.manques()).isNotEmpty();
    }
}
