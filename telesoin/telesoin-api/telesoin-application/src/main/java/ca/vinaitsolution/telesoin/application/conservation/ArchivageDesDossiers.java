package ca.vinaitsolution.telesoin.application.conservation;

import ca.vinaitsolution.telesoin.application.donnees.Horodatage;
import ca.vinaitsolution.telesoin.domain.conservation.DepotArchives;
import ca.vinaitsolution.telesoin.domain.conservation.DossierArchive;
import ca.vinaitsolution.telesoin.domain.conservation.EntrepotDesArchives;
import ca.vinaitsolution.telesoin.domain.conservation.EpurationApprouvee;
import ca.vinaitsolution.telesoin.domain.conservation.PaquetScelle;
import ca.vinaitsolution.telesoin.domain.conservation.ProducteurDuPaquetDArchive;
import ca.vinaitsolution.telesoin.domain.conservation.ProducteurDuPaquetDArchive.PaquetEnClair;
import ca.vinaitsolution.telesoin.domain.donnees.ArchiveChiffree;
import ca.vinaitsolution.telesoin.domain.donnees.ChiffreurDArchive;
import ca.vinaitsolution.telesoin.domain.donnees.CleEnregistree;
import ca.vinaitsolution.telesoin.domain.donnees.Consignation;
import ca.vinaitsolution.telesoin.domain.donnees.DepotClesDuDestinataire;
import ca.vinaitsolution.telesoin.domain.donnees.EnTeteDuPaquet;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

/**
 * Scelle et range le paquet d'archive d'un dossier échu (Devis 16.19, ADR-0092), pour l'épuration approuvée qui
 * le désigne : rien de neuf n'est écrit pour l'archivage, tout passe par des ports.
 *
 * <ol>
 *   <li>le dossier entier est produit par {@link ProducteurDuPaquetDArchive} — l'export du dossier (ZIP ou FHIR R4,
 *       ADR-0088), au format que la configuration fixe, branché par l'infrastructure : la conservation, module du
 *       socle, ne dépend pas du module de l'usager;</li>
 *   <li>il est chiffré en OpenPGP pour la clé du destinataire en vigueur, s'il y en a une (ADR-0083), comme
 *       l'export et l'extraction de fin de contrat;</li>
 *   <li>l'empreinte SHA-256 est prise sur les octets ainsi scellés, puis le paquet est rangé par
 *       {@link EntrepotDesArchives} — l'entrepôt de documents de l'usager (ADR-0061), chiffré au repos (ADR-0060) :
 *       sa destruction future l'emportera;</li>
 *   <li>l'archivage est inscrit, en ajout seul : le dossier passe en lecture seule.</li>
 * </ol>
 */
public class ArchivageDesDossiers {

    private final ProducteurDuPaquetDArchive producteur;
    private final Scellement scellement;
    private final Rangement rangement;
    private final Horodatage horodatage;

    /** Comment le paquet est chiffré pour son destinataire (ADR-0083). */
    public record Scellement(DepotClesDuDestinataire cles, ChiffreurDArchive chiffreur) {
    }

    /** Où le paquet est rangé, et où l'archivage est inscrit. */
    public record Rangement(EntrepotDesArchives entrepot, DepotArchives depot) {
    }

    public ArchivageDesDossiers(ProducteurDuPaquetDArchive producteur, Scellement scellement, Rangement rangement,
                                Horodatage horodatage) {
        this.producteur = producteur;
        this.scellement = scellement;
        this.rangement = rangement;
        this.horodatage = horodatage;
    }

    /** Archive le dossier de cet usager, désigné au rang {@code rang} de l'épuration approuvée. */
    public DossierArchive archiver(EpurationApprouvee approbation, int rang, UUID usager) {
        IdentifiantEtablissement etablissement = approbation.etablissement();
        PaquetEnClair dossier = producteur.produire(approbation, usager);
        Consignation archivage = new Consignation(horodatage.nouvelIdentifiant(), etablissement,
                approbation.approuveePar(), horodatage.maintenant());
        Optional<CleEnregistree> cle = scellement.cles().enVigueur(etablissement);
        byte[] scelle = cle.map(enregistree -> chiffrer(enregistree, archivage, dossier.octets()))
                .orElseGet(dossier::octets);
        rangement.entrepot().deposer(etablissement, usager, archivage.identifiant(), scelle);
        DossierArchive archive = new DossierArchive(archivage, usager,
                approbation.proposition().consignation().identifiant(), rang,
                new PaquetScelle(archivage.identifiant(), dossier.nomDuFichier() + (cle.isPresent() ? ".gpg" : ""),
                        dossier.format().name(), scelle.length, sha256(scelle),
                        cle.map(enregistree -> enregistree.cle().empreinte().valeur())));
        rangement.depot().archiver(archive);
        return archive;
    }

    private byte[] chiffrer(CleEnregistree cle, Consignation archivage, byte[] clair) {
        ByteArrayOutputStream destination = new ByteArrayOutputStream();
        ArchiveChiffree archive = scellement.chiffreur().ouvrir(cle.cle(), new EnTeteDuPaquet(archivage.identifiant(),
                archivage.etablissement(), archivage.a(), archivage.par()), destination);
        try {
            // Le flux n'est pas fermé : terminer() clôt le chiffrement, comme pour l'export (ADR-0083).
            archive.flux().write(clair);
        } catch (IOException ecriture) {
            throw new UncheckedIOException(ecriture);
        }
        archive.terminer();
        return destination.toByteArray();
    }

    /** L'empreinte SHA-256 des octets, en hexadécimal minuscule. */
    static String sha256(byte[] octets) {
        return condenser("SHA-256", octets);
    }

    /**
     * Condensat hexadécimal par l'algorithme nommé. L'algorithme est un paramètre, comme pour
     * {@code EmpreinteDuContenu} : le rattrapage imposé par {@code MessageDigest.getInstance} devient atteignable
     * par un essai.
     */
    static String condenser(String algorithme, byte[] octets) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance(algorithme).digest(octets));
        } catch (NoSuchAlgorithmException absent) {
            throw new IllegalStateException("L'algorithme « %s » devrait être disponible.".formatted(algorithme),
                    absent);
        }
    }
}
