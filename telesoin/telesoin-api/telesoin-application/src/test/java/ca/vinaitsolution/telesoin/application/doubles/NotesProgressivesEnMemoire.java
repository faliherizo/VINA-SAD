package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.intervention.BrouillonDeNote;
import ca.vinaitsolution.telesoin.domain.intervention.DepotBrouillonsDeNotes;
import ca.vinaitsolution.telesoin.domain.intervention.DepotGabaritsDeNotes;
import ca.vinaitsolution.telesoin.domain.intervention.DepotInterventions;
import ca.vinaitsolution.telesoin.domain.intervention.DepotRetraitsDeGabarits;
import ca.vinaitsolution.telesoin.domain.intervention.GabaritDeNote;
import ca.vinaitsolution.telesoin.domain.intervention.NoteIntervention;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.questionnaire.RetraitDeVersion;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Doublures en mémoire des brouillons et des gabarits de notes (ADR-0057). */
public final class NotesProgressivesEnMemoire {

    private NotesProgressivesEnMemoire() {
    }

    /** Brouillons; l'inscription écrit la note dans le dépôt des interventions donné. */
    public static final class Brouillons implements DepotBrouillonsDeNotes {

        public final Map<UUID, BrouillonDeNote> contenu = new LinkedHashMap<>();
        private final DepotInterventions interventions;

        public Brouillons(DepotInterventions interventions) {
            this.interventions = interventions;
        }

        @Override
        public void enregistrer(BrouillonDeNote brouillon) {
            contenu.put(brouillon.identifiant(), brouillon);
        }

        @Override
        public void inscrire(BrouillonDeNote brouillon, NoteIntervention note) {
            interventions.consigner(note);
            enregistrer(brouillon);
        }

        @Override
        public Optional<BrouillonDeNote> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
            return Optional.ofNullable(contenu.get(identifiant))
                    .filter(brouillon -> brouillon.etablissement().equals(contexte.etablissement()));
        }

        @Override
        public List<BrouillonDeNote> enCoursDe(ContexteAutorisation contexte, IdentifiantUsager usager, String auteur,
                                               int limite) {
            return contenu.values().stream()
                    .filter(brouillon -> brouillon.etablissement().equals(contexte.etablissement()))
                    .filter(brouillon -> brouillon.usager().equals(usager) && brouillon.appartientA(auteur))
                    .filter(BrouillonDeNote::estEnCours)
                    .sorted(Comparator.comparing(BrouillonDeNote::modifieA).reversed())
                    .limit(limite)
                    .toList();
        }
    }

    /** Gabarits en versions; la plus récente de chaque code fait foi. */
    public static final class Gabarits implements DepotGabaritsDeNotes {

        public final List<GabaritDeNote> versions = new ArrayList<>();

        @Override
        public void definir(GabaritDeNote gabarit) {
            versions.add(gabarit);
        }

        @Override
        public List<GabaritDeNote> enVigueur(IdentifiantEtablissement etablissement) {
            Map<String, GabaritDeNote> derniers = new LinkedHashMap<>();
            versions.stream().filter(gabarit -> gabarit.etablissement().equals(etablissement))
                    .forEach(gabarit -> derniers.merge(gabarit.code(), gabarit,
                            (avant, apres) -> apres.version() > avant.version() ? apres : avant));
            return List.copyOf(derniers.values());
        }

        @Override
        public Optional<GabaritDeNote> enVigueur(IdentifiantEtablissement etablissement, String code) {
            return enVigueur(etablissement).stream().filter(gabarit -> gabarit.code().equals(code)).findFirst();
        }

        @Override
        public List<GabaritDeNote> versions(IdentifiantEtablissement etablissement, String code) {
            return versions.stream()
                    .filter(gabarit -> gabarit.etablissement().equals(etablissement) && gabarit.code().equals(code))
                    .sorted(Comparator.comparingInt(GabaritDeNote::version).reversed())
                    .toList();
        }
    }

    /** Retraits de versions de gabarits, en ajout seul, une fois par version (US-615). */
    public static final class RetraitsDeGabarits implements DepotRetraitsDeGabarits {

        public final List<RetraitDeVersion> consignes = new ArrayList<>();

        @Override
        public void consigner(RetraitDeVersion retrait) {
            if (consignes.stream().anyMatch(deja -> deja.etablissement().equals(retrait.etablissement())
                    && deja.vise(retrait.code(), retrait.numeroVersion()))) {
                throw new IllegalStateException("Une version ne se retire qu'une fois.");
            }
            consignes.add(retrait);
        }

        @Override
        public List<RetraitDeVersion> retraits(IdentifiantEtablissement etablissement) {
            return consignes.stream().filter(retrait -> retrait.etablissement().equals(etablissement)).toList();
        }

        @Override
        public List<RetraitDeVersion> retraits(IdentifiantEtablissement etablissement, String code) {
            return retraits(etablissement).stream().filter(retrait -> retrait.code().equals(code)).toList();
        }
    }
}
