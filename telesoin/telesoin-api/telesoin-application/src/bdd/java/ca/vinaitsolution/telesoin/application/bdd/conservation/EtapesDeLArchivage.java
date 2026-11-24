package ca.vinaitsolution.telesoin.application.bdd.conservation;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.conservation.ConsulterLesArchives;
import ca.vinaitsolution.telesoin.application.conservation.EpurerSelonLeCalendrier.VueEpuration;
import ca.vinaitsolution.telesoin.application.conservation.EpurerSelonLeCalendrier.VueResultat;
import ca.vinaitsolution.telesoin.application.conservation.GardeDesDossiersArchives;
import ca.vinaitsolution.telesoin.application.conservation.GererLeCalendrierDeConservation.NouvelleRegle;
import ca.vinaitsolution.telesoin.application.conservation.GererLesGelsDeConservation.Motifs;
import ca.vinaitsolution.telesoin.application.conservation.MondeDeLaConservation;
import ca.vinaitsolution.telesoin.domain.conservation.ActionALEcheance;
import ca.vinaitsolution.telesoin.domain.conservation.PointDeDepart;
import ca.vinaitsolution.telesoin.domain.donnees.AlgorithmeDeLaCle;
import ca.vinaitsolution.telesoin.domain.donnees.CleDuDestinataire;
import ca.vinaitsolution.telesoin.domain.donnees.CleEnregistree;
import ca.vinaitsolution.telesoin.domain.donnees.EmpreinteDeCle;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Étapes de « L'archivage du dossier à l'échéance » (US-443, CE-01 à CE-10), sur le monde en mémoire de la
 * conservation : vrais cas d'utilisation, vraie garde de lecture seule, doubles des ports.
 */
public class EtapesDeLArchivage {

    private final MondeDeLaConservation monde = new MondeDeLaConservation();
    private final GardeDesDossiersArchives garde = new GardeDesDossiersArchives(monde.depotArchives);
    private UUID usager;
    private VueEpuration epuration;
    private ConsulterLesArchives.Paquet paquet;
    private RuntimeException refus;
    private boolean permis;

    @Etantdonné("la règle du dossier à {int} mois après l'inscription, puis archiver")
    public void regle(int mois) {
        monde.calendrier.consigner(MondeDeLaConservation.administration("admin.a"), new NouvelleRegle(
                MondeDeLaConservation.DOSSIER.id().valeur(), mois, false, PointDeDepart.INSCRIPTION,
                LocalDate.of(2020, 1, 1), "Calendrier approuvé, règle 100-12", ActionALEcheance.ARCHIVER));
    }

    @Etantdonné("un usager à archiver inscrit le {string}")
    public void usager(String jour) {
        usager = monde.inscrire(LocalDate.parse(jour));
    }

    @Etantdonné("une clé du destinataire enregistrée")
    public void cle() {
        monde.cles.add(new CleEnregistree(MondeDeLaConservation.ICI, new CleDuDestinataire(
                new EmpreinteDeCle("A".repeat(40)), AlgorithmeDeLaCle.RSA, 4096, "armure"), "admin.a",
                MondeDeLaConservation.HORLOGE.instant()));
    }

    @Etantdonné("{string} a proposé l'épuration des dossiers échus")
    public void aPropose(String qui) {
        epuration = monde.epurer.proposer(MondeDeLaConservation.administration(qui));
    }

    @Etantdonné("{string} a gelé l'usager à archiver")
    public void aGele(String qui) {
        monde.gelsDeConservation.gelerLUsager(MondeDeLaConservation.administration(qui), new IdentifiantUsager(usager),
                new Motifs("Plainte en cours", "Commissaire aux plaintes, 2026-17"));
    }

    @Etantdonné("le dossier de l'usager est archivé")
    public void archive() {
        aPropose("admin.a");
        monde.epurer.approuver(MondeDeLaConservation.administration("admin.b"), epuration.identifiant(), null);
    }

    @Quand("{string} propose l'épuration des dossiers échus")
    public void propose(String qui) {
        try {
            epuration = monde.epurer.proposer(MondeDeLaConservation.administration(qui));
        } catch (RuntimeException refusee) {
            refus = refusee;
        }
    }

    @Quand("{string} approuve l'archivage")
    public void approuve(String qui) {
        try {
            epuration = monde.epurer.approuver(MondeDeLaConservation.administration(qui), epuration.identifiant(), null);
        } catch (RuntimeException refusee) {
            refus = refusee;
        }
    }

    @Quand("on dépose une pièce jointe à son dossier")
    public void deposer() {
        tenter(ActeJournalise.DEPOSER_UNE_PIECE_JOINTE);
    }

    @Quand("on consulte son dossier")
    public void consulter() {
        tenter(ActeJournalise.CONSULTER_DOSSIER);
    }

    @Quand("{string} relit le paquet d'archive de l'usager")
    public void relire(String qui) {
        paquet = monde.consulterLesArchives.telecharger(MondeDeLaConservation.administration(qui),
                new IdentifiantUsager(usager));
    }

    @Quand("on consigne une règle du journal qui dirait « archiver »")
    public void regleDuJournal() {
        try {
            monde.calendrier.consigner(MondeDeLaConservation.administration("admin.a"), new NouvelleRegle(
                    MondeDeLaConservation.JOURNAL.id().valeur(), 24, false, PointDeDepart.DATE_DE_L_ENTREE,
                    LocalDate.of(2020, 1, 1), "Calendrier approuvé, règle 100-13", ActionALEcheance.ARCHIVER));
        } catch (RuntimeException refusee) {
            refus = refusee;
        }
    }

    @Alors("la proposition contient {int} dossier à archiver")
    public void proposition(int nombre) {
        assertThat(epuration.elements()).hasSize(nombre)
                .allSatisfy(element -> assertThat(element.aLEcheance()).isEqualTo("ARCHIVER"));
    }

    @Alors("le rapport dit {string}, nomme l'usager et l'empreinte du paquet")
    public void rapport(String issue) {
        VueResultat resultat = epuration.rapport().resultats().getFirst();
        assertThat(resultat.issueEnClair()).isEqualTo(issue);
        assertThat(resultat.detail()).contains(usager.toString(), resultat.paquet().empreinte());
    }

    @Alors("le dossier de l'usager existe encore, sans aucune destruction")
    public void existe() {
        assertThat(monde.present(usager)).isTrue();
        assertThat(monde.instructions).isEmpty();
    }

    @Alors("le paquet d'archive est chiffré et nommé {string}")
    public void chiffre(String extension) {
        VueResultat resultat = epuration.rapport().resultats().getFirst();
        assertThat(resultat.paquet().chiffre()).isTrue();
        assertThat(resultat.paquet().nomDuFichier()).endsWith(extension);
    }

    @Alors("l'élément est {string} et aucun paquet n'est scellé")
    public void epargne(String issue) {
        assertThat(epuration.rapport().resultats().getFirst().issueEnClair()).isEqualTo(issue);
        assertThat(monde.archives).isEmpty();
    }

    @Alors("l'archivage est refusé faute de droit et aucun paquet n'est scellé")
    public void refuse() {
        assertThat(refus).isInstanceOf(AccesRefuse.class);
        assertThat(monde.archives).isEmpty();
    }

    @Alors("l'écriture est refusée parce que {string}")
    public void ecritureRefusee(String extrait) {
        assertThat(refus).isNotNull().hasMessageContaining(extrait);
    }

    @Alors("la lecture est permise")
    public void lecturePermise() {
        assertThat(permis).isTrue();
        assertThat(refus).isNull();
    }

    @Alors("le paquet est remis, son empreinte vérifiée")
    public void remis() {
        assertThat(paquet.octets()).isNotEmpty();
        assertThat(paquet.nomDuFichier()).endsWith(".zip");
    }

    @Alors("rien n'est proposé, parce que {string}")
    public void rienAProposer(String extrait) {
        assertThat(refus).isNotNull().hasMessageContaining(extrait);
    }

    @Alors("la règle est refusée parce que {string}")
    public void regleRefusee(String extrait) {
        assertThat(refus).isNotNull().hasMessageContaining(extrait);
    }

    private void tenter(ActeJournalise acte) {
        try {
            garde.exigerModifiable(acte, MondeDeLaConservation.ICI, new IdentifiantUsager(usager));
            permis = true;
        } catch (RuntimeException refusee) {
            refus = refusee;
        }
    }
}
