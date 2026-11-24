package ca.vinaitsolution.telesoin.application.conservation;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.conservation.DepotArchives;
import ca.vinaitsolution.telesoin.domain.conservation.DossierArchive;
import ca.vinaitsolution.telesoin.domain.conservation.EntrepotDesArchives;
import ca.vinaitsolution.telesoin.domain.conservation.FormatDuPaquetDArchive;
import ca.vinaitsolution.telesoin.domain.conservation.NomsDesUsagers;
import ca.vinaitsolution.telesoin.domain.conservation.PaquetScelle;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/**
 * Devis 16.19 (ADR-0092) — les dossiers archivés, en conservation semi-active : leur liste, et la relecture de
 * chaque paquet d'archive, pour qui en a la permission. Chaque relecture est journalisée, l'usager nommé.
 *
 * <p>Le paquet se relit tel qu'il a été scellé — chiffré en OpenPGP s'il l'a été : seul le détenteur de la clé
 * privée du destinataire le déchiffre. Son empreinte SHA-256 se revérifie avant de le remettre; un paquet altéré
 * à l'entrepôt n'est jamais remis.
 */
public class ConsulterLesArchives {

    static final String CONSULTER = "conservation.archives.consulter";

    private final DepotArchives archives;
    private final NomsDesUsagers noms;
    private final EntrepotDesArchives entrepot;

    public ConsulterLesArchives(DepotArchives archives, NomsDesUsagers noms, EntrepotDesArchives entrepot) {
        this.archives = archives;
        this.noms = noms;
        this.entrepot = entrepot;
    }

    /**
     * @param nomAffichage nom de l'usager, s'il est lisible; {@code null} sinon
     * @param chiffrePour  empreinte de la clé du destinataire, {@code null} pour un paquet en clair
     */
    public record VueArchive(UUID usager, String nomAffichage, Instant archiveLe, String archivePar,
                             UUID epuration, String nomDuFichier, String format, String formatEnClair, long taille,
                             String empreinte, String chiffrePour) {
    }

    /** Le paquet tel qu'il a été scellé, prêt à télécharger. */
    public record Paquet(String nomDuFichier, String typeDuContenu, byte[] octets) {
    }

    @Journalise(ActeJournalise.CONSULTER_LES_ARCHIVES)
    public List<VueArchive> lister(ContexteAutorisation contexte) {
        contexte.exigerPermission(CONSULTER, Role.ROLE_TS_ADMINISTRATION);
        List<DossierArchive> lus = archives.de(contexte.etablissement());
        Map<UUID, String> nommes = noms.noms(contexte, lus.stream().map(DossierArchive::usager).toList());
        return lus.stream().map(archive -> vue(archive, nommes::get)).toList();
    }

    @Journalise(ActeJournalise.TELECHARGER_UNE_ARCHIVE)
    public Paquet telecharger(ContexteAutorisation contexte, IdentifiantUsager usager) {
        contexte.exigerPermission(CONSULTER, Role.ROLE_TS_ADMINISTRATION);
        IdentifiantEtablissement etablissement = contexte.etablissement();
        DossierArchive archive = archives.de(etablissement, usager.valeur())
                .orElseThrow(() -> new RessourceIntrouvable("Aucun dossier archivé pour cet usager."));
        PaquetScelle paquet = archive.paquet();
        byte[] octets = entrepot.lire(etablissement, usager.valeur(), paquet.identifiant());
        if (!ArchivageDesDossiers.sha256(octets).equals(paquet.empreinte())) {
            throw new IllegalStateException("Le paquet d'archive " + paquet.identifiant() + " ne correspond plus à "
                    + "son empreinte.");
        }
        return new Paquet(paquet.nomDuFichier(), typeDuContenu(paquet), octets);
    }

    private static String typeDuContenu(PaquetScelle paquet) {
        return paquet.estChiffre() ? "application/pgp-encrypted"
                : FormatDuPaquetDArchive.valueOf(paquet.format()).typeDeMedia();
    }

    private static VueArchive vue(DossierArchive archive, Function<UUID, String> noms) {
        PaquetScelle paquet = archive.paquet();
        return new VueArchive(archive.usager(), noms.apply(archive.usager()), archive.consignation().a(),
                archive.consignation().par(), archive.proposition(), paquet.nomDuFichier(), paquet.format(),
                FormatDuPaquetDArchive.valueOf(paquet.format()).libelle(), paquet.taille(), paquet.empreinte(),
                paquet.chiffrePour().orElse(null));
    }
}
