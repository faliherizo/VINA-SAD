package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.journal.AncrageDuJournal;
import ca.vinaitsolution.telesoin.domain.journal.ChaineDuJournal;
import ca.vinaitsolution.telesoin.domain.journal.CoffreDesAncrages;
import ca.vinaitsolution.telesoin.domain.journal.CoffreDesAncragesInjoignable;
import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.journal.EntreeJournal;
import ca.vinaitsolution.telesoin.domain.journal.FonctionDEmpreinte;
import ca.vinaitsolution.telesoin.domain.journal.MaillonDuJournal;
import ca.vinaitsolution.telesoin.domain.journal.TeteDeChaine;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Chaîne du journal et coffre de ses témoins, en mémoire. */
public final class JournalChaineEnMemoire {

    private static final FonctionDEmpreinte EMPREINTE =
            forme -> new Empreinte("%016x".formatted((long) forme.hashCode()));

    private JournalChaineEnMemoire() {
    }

    /** La chaîne d'un seul établissement; les autres n'ont rien scellé. */
    public static final class Chaine implements ChaineDuJournal {
        public final List<MaillonDuJournal> maillons = new ArrayList<>();
        private final IdentifiantEtablissement etablissement;
        private TeteDeChaine tete = TeteDeChaine.origine();

        public Chaine(IdentifiantEtablissement etablissement) {
            this.etablissement = etablissement;
        }

        public void sceller(int nombre) {
            for (int i = 0; i < nombre; i++) {
                MaillonDuJournal maillon = tete.sceller(new EntreeJournal(UUID.randomUUID(), etablissement, "inf", Set.of(),
                        ActeJournalise.CONSULTER_COHORTE, null, Instant.EPOCH, 1, true), EMPREINTE);
                maillons.add(maillon);
                tete = maillon.commeTete();
            }
        }

        /** Réécrit toute la chaîne, empreintes recalculées : cohérente, et fausse. */
        public void reecrire() {
            int nombre = maillons.size();
            maillons.clear();
            tete = TeteDeChaine.origine();
            sceller(nombre);
        }

        /** Retire les dernières entrées, tête comprise. */
        public void tronquer(int nombre) {
            maillons.subList(maillons.size() - nombre, maillons.size()).clear();
            tete = maillons.getLast().commeTete();
        }

        @Override
        public List<MaillonDuJournal> maillons(IdentifiantEtablissement vise, long apres, int limite) {
            return maillons.stream().filter(maillon -> etablissement.equals(vise) && maillon.rang() > apres).limit(limite)
                    .toList();
        }

        @Override
        public TeteDeChaine tete(IdentifiantEtablissement vise) {
            return etablissement.equals(vise) ? tete : TeteDeChaine.origine();
        }

        @Override
        public long entreesAnterieuresAuScellement(IdentifiantEtablissement vise) {
            return 0;
        }
    }

    public static final class Coffre implements CoffreDesAncrages {
        public final Set<AncrageDuJournal> temoins = new LinkedHashSet<>();
        public boolean configure = true;
        public boolean joignable = true;

        @Override
        public boolean estConfigure() {
            return configure;
        }

        @Override
        public void deposer(AncrageDuJournal ancrage) {
            exigerJoignable();
            temoins.add(ancrage);
        }

        @Override
        public List<AncrageDuJournal> deposes(IdentifiantEtablissement etablissement) {
            exigerJoignable();
            return temoins.stream().filter(temoin -> temoin.etablissement().equals(etablissement)).toList();
        }

        private void exigerJoignable() {
            if (!joignable) {
                throw new CoffreDesAncragesInjoignable("coffre d'essai injoignable");
            }
        }
    }
}
