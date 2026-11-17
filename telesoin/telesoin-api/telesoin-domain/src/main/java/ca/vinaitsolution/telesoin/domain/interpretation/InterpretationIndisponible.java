package ca.vinaitsolution.telesoin.domain.interpretation;

/**
 * Le rédacteur n'a pas pu produire de lecture.
 *
 * <p>Exception distincte de {@code RegleMetierViolee} : ce n'est pas la demande qui est fautive,
 * c'est le service qui manque. L'écran doit donc dire « l'aide à l'interprétation est momentanément
 * indisponible » et non « votre demande est refusée » — et surtout ne rien inventer pour combler.
 */
public class InterpretationIndisponible extends RuntimeException {

    public InterpretationIndisponible(String message) {
        super(message);
    }

    public InterpretationIndisponible(String message, Throwable cause) {
        super(message, cause);
    }
}
