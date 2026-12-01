package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.journal.ConsulterLeJournal;
import ca.vinaitsolution.telesoin.application.journal.ConsulterLeJournalDeLExploitation;
import ca.vinaitsolution.telesoin.application.journal.ConsulterUtilisation;
import ca.vinaitsolution.telesoin.application.sante.ConsulterLaChronologie;
import ca.vinaitsolution.telesoin.application.sante.VuesDuDossierDeSante;
import ca.vinaitsolution.telesoin.application.soutien.AgirSousAccesDeSoutien;
import ca.vinaitsolution.telesoin.application.tache.GererLesTaches;
import ca.vinaitsolution.telesoin.application.usager.GererLaFicheUsager;
import ca.vinaitsolution.telesoin.application.usager.GererLesUsagers;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.sante.StatutAllergie;
import ca.vinaitsolution.telesoin.domain.sante.StatutAllergiqueDuDossier;
import ca.vinaitsolution.telesoin.domain.sante.StatutConsultation;
import ca.vinaitsolution.telesoin.domain.sante.StatutProbleme;
import ca.vinaitsolution.telesoin.domain.tache.OrigineTache;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.BeanDescription;
import com.fasterxml.jackson.databind.SerializationConfig;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.ser.BeanPropertyWriter;
import com.fasterxml.jackson.databind.ser.BeanSerializerModifier;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Les valeurs codées que la couche application rédige en français dans ses vues, et que la frontière web rend dans
 * la langue de la requête (critère 1.2, extension d'ADR-0123).
 *
 * <p>Chaque ligne nomme une vue, la propriété qui porte le <strong>code</strong> stable, celle qui porte le
 * <strong>libellé</strong> français, et l'énumération du code. Les cas d'utilisation restent inchangés : ils ignorent
 * la langue de la requête, et leurs essais lisent toujours le français. Ajouter une vue, c'est ajouter une ligne.
 *
 * <p>La traduction se fait à l'écriture du JSON, par {@link LibellesDesValeurs} — le mécanisme des valeurs exposées,
 * clé {@code valeur.<énumération>.<constante>} —, où que la vue soit imbriquée. Un code absent ou inconnu de
 * l'énumération laisse le libellé français tel quel.
 */
@Component
public final class ValeursCodeesDesVues extends SimpleModule {

    /** Une valeur codée d'une vue : son code, son libellé, et l'énumération qui donne sens au code. */
    public record ValeurCodee(Class<? extends Record> vue, String code, String libelle,
                              Class<? extends Enum<?>> enumeration) {
    }

    static final List<ValeurCodee> VALEURS = List.of(
            // Statuts du dossier de santé et volet allergique.
            new ValeurCodee(VuesDuDossierDeSante.VueProbleme.class, "statut", "statutLibelle", StatutProbleme.class),
            new ValeurCodee(VuesDuDossierDeSante.VueAllergie.class, "statut", "statutLibelle", StatutAllergie.class),
            new ValeurCodee(VuesDuDossierDeSante.VueConsultation.class, "statut", "statutLibelle",
                    StatutConsultation.class),
            new ValeurCodee(VuesDuDossierDeSante.VueStatutAllergique.class, "etat", "libelle",
                    StatutAllergiqueDuDossier.Etat.class),
            // Natures de la chronologie.
            new ValeurCodee(ConsulterLaChronologie.Entree.class, "nature", "natureLibelle",
                    ConsulterLaChronologie.Nature.class),
            // Actes du journal.
            new ValeurCodee(ConsulterLeJournal.VueEntree.class, "acte", "libelleActe", ActeJournalise.class),
            new ValeurCodee(ConsulterLeJournalDeLExploitation.VueActe.class, "acte", "libelleActe",
                    ActeJournalise.class),
            new ValeurCodee(ConsulterUtilisation.LigneActe.class, "acte", "libelle", ActeJournalise.class),
            new ValeurCodee(AgirSousAccesDeSoutien.VueEntree.class, "acte", "libelleActe", ActeJournalise.class),
            // Origines de tâche.
            new ValeurCodee(GererLesTaches.VueTache.class, "origine", "libelleOrigine", OrigineTache.class),
            // Sources de fiche d'usager.
            new ValeurCodee(GererLesUsagers.VueUsager.class, "source", "libelleSource", SourceUsager.class),
            new ValeurCodee(GererLaFicheUsager.VueIdentite.class, "source", "libelleSource", SourceUsager.class));

    public ValeursCodeesDesVues(LibellesDesValeurs libelles) {
        this(libelles, VALEURS);
    }

    ValeursCodeesDesVues(LibellesDesValeurs libelles, List<ValeurCodee> valeurs) {
        super("ValeursCodeesDesVues");
        setSerializerModifier(new Traduction(libelles, valeurs));
    }

    static final class Traduction extends BeanSerializerModifier {

        private final transient LibellesDesValeurs libelles;
        private final transient List<ValeurCodee> valeurs;

        Traduction(LibellesDesValeurs libelles, List<ValeurCodee> valeurs) {
            this.libelles = libelles;
            this.valeurs = valeurs;
        }

        @Override
        public List<BeanPropertyWriter> changeProperties(SerializationConfig configuration, BeanDescription vue,
                                                         List<BeanPropertyWriter> proprietes) {
            valeurs.stream().filter(valeur -> valeur.vue().equals(vue.getBeanClass()))
                    .forEach(valeur -> traduire(valeur, proprietes));
            return proprietes;
        }

        private void traduire(ValeurCodee valeur, List<BeanPropertyWriter> proprietes) {
            Optional<BeanPropertyWriter> code = nommee(proprietes, valeur.code());
            Optional<BeanPropertyWriter> libelle = nommee(proprietes, valeur.libelle());
            if (code.isEmpty() || libelle.isEmpty()) {
                return;
            }
            proprietes.set(proprietes.indexOf(libelle.get()),
                    new LibelleTraduit(libelle.get(), code.get(), valeur.enumeration(), libelles));
        }

        private static Optional<BeanPropertyWriter> nommee(List<BeanPropertyWriter> proprietes, String nom) {
            return proprietes.stream().filter(propriete -> propriete.getName().equals(nom)).findFirst();
        }
    }

    /** Le libellé français d'une vue, rendu dans la langue de la requête d'après le code voisin. */
    static final class LibelleTraduit extends BeanPropertyWriter {

        private static final long serialVersionUID = 1L;

        private final transient BeanPropertyWriter code;
        private final Class<? extends Enum<?>> enumeration;
        private final transient LibellesDesValeurs libelles;

        LibelleTraduit(BeanPropertyWriter libelle, BeanPropertyWriter code, Class<? extends Enum<?>> enumeration,
                       LibellesDesValeurs libelles) {
            super(libelle);
            this.code = code;
            this.enumeration = enumeration;
            this.libelles = libelles;
        }

        @Override
        public void serializeAsField(Object vue, JsonGenerator generateur, SerializerProvider fournisseur)
                throws Exception {
            Optional<Enum<?>> valeur = constante(code.get(vue));
            if (!(get(vue) instanceof String francais) || valeur.isEmpty()) {
                super.serializeAsField(vue, generateur, fournisseur);
                return;
            }
            generateur.writeFieldName(_name);
            generateur.writeString(libelles.libelle(valeur.get(), francais));
        }

        private Optional<Enum<?>> constante(Object code) {
            String nom = code instanceof Enum<?> enumere ? enumere.name() : String.valueOf(code);
            return Arrays.stream(enumeration.getEnumConstants()).<Enum<?>>map(constante -> constante)
                    .filter(constante -> constante.name().equals(nom)).findFirst();
        }
    }
}
