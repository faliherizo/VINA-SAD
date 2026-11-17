package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.UUID;
import java.util.function.Function;

/**
 * Port de l'effacement physique des lignes visées par une instruction.
 *
 * <p>L'effacement et l'inscription de son journal forment une seule unité : l'adaptateur efface,
 * remet ce qu'il a fait à {@code consigner} — qui établit et inscrit le journal — et ne valide le
 * tout que si les deux réussissent. Une destruction sans journal, ou un journal sans destruction,
 * sont précisément ce que le contrat interdit de laisser croire.
 */
public interface EffaceurDeDonnees {

    /** L'usager existe-t-il dans cet établissement ? Rien d'autre n'en est lu. */
    boolean usagerPresent(IdentifiantEtablissement etablissement, UUID usager);

    JournalDEffacement effacer(InstructionDeDestruction instruction,
                               Function<Effacement, JournalDEffacement> consigner);
}
