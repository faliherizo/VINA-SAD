package ca.vinaitsolution.telesoin.application.donnees;

import ca.vinaitsolution.telesoin.domain.donnees.AlgorithmeDeLaCle;
import ca.vinaitsolution.telesoin.domain.donnees.ArchiveChiffree;
import ca.vinaitsolution.telesoin.domain.donnees.ChiffrementDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.ChiffreurDArchive;
import ca.vinaitsolution.telesoin.domain.donnees.CleDuDestinataire;
import ca.vinaitsolution.telesoin.domain.donnees.CleEnregistree;
import ca.vinaitsolution.telesoin.domain.donnees.ClePubliqueIllisible;
import ca.vinaitsolution.telesoin.domain.donnees.DepotClesDuDestinataire;
import ca.vinaitsolution.telesoin.domain.donnees.EmpreinteDeCle;
import ca.vinaitsolution.telesoin.domain.donnees.EnTeteDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.LecteurDeClePublique;
import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.io.ByteArrayOutputStream;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Doubles de la clé du destinataire et du chiffrement (ADR-0083), partagés par les essais des données. */
final class DoublesDuDestinataire {

    static final EmpreinteDeCle EMPREINTE_A = new EmpreinteDeCle("A".repeat(40));
    static final EmpreinteDeCle EMPREINTE_B = new EmpreinteDeCle("B".repeat(40));
    static final Empreinte EMPREINTE_DU_CHIFFRE = new Empreinte("c".repeat(64));

    private DoublesDuDestinataire() {
    }

    static CleDuDestinataire cle(EmpreinteDeCle empreinte) {
        return new CleDuDestinataire(empreinte, AlgorithmeDeLaCle.RSA, 4096, "-----BEGIN PGP PUBLIC KEY BLOCK-----");
    }

    /** Registre en mémoire : la dernière enregistrée de l'établissement est en vigueur. */
    static final class ClesEnMemoire implements DepotClesDuDestinataire {

        final List<CleEnregistree> lignes = new ArrayList<>();

        @Override
        public void enregistrer(CleEnregistree cle) {
            lignes.add(cle);
        }

        @Override
        public Optional<CleEnregistree> enVigueur(IdentifiantEtablissement etablissement) {
            return lignes.reversed().stream().filter(cle -> cle.etablissement().equals(etablissement)).findFirst();
        }
    }

    /** Lit « A » ou « B » comme la clé de cette empreinte; refuse tout autre texte. */
    static final class LecteurDEssai implements LecteurDeClePublique {

        @Override
        public CleDuDestinataire lire(String armure) {
            return switch (armure) {
                case "A" -> cle(EMPREINTE_A);
                case "B" -> cle(EMPREINTE_B);
                default -> throw new ClePubliqueIllisible("refus.essai.donnees.cle-publique-illisible",
                        "Clé publique illisible.");
            };
        }
    }

    /** « Chiffre » en entourant l'archive de crochets : assez pour voir qu'elle est passée par lui, et en entier. */
    static final class ChiffreurDEssai implements ChiffreurDArchive {

        final List<CleDuDestinataire> cles = new ArrayList<>();

        @Override
        public ArchiveChiffree ouvrir(CleDuDestinataire cle, EnTeteDuPaquet entete, OutputStream destination) {
            cles.add(cle);
            ecrire(destination, "PGP[");
            OutputStream flux = new FilterOutputStream(destination);
            return new ArchiveChiffree() {
                @Override
                public OutputStream flux() {
                    return flux;
                }

                @Override
                public ChiffrementDuPaquet terminer() {
                    ecrire(destination, "]");
                    return new ChiffrementDuPaquet(cle.empreinte(), EMPREINTE_DU_CHIFFRE, 42);
                }
            };
        }

        private static void ecrire(OutputStream destination, String texte) {
            try {
                destination.write(texte.getBytes(StandardCharsets.UTF_8));
            } catch (IOException echec) {
                throw new UncheckedIOException(echec);
            }
        }
    }

    static String texte(ByteArrayOutputStream destination) {
        return destination.toString(StandardCharsets.UTF_8);
    }
}
