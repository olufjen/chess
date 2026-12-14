package no.chess.web.model.game.strategy;

import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import aima.core.logic.planning.ActionSchema;
import no.chess.web.model.Position;
import no.chess.web.model.game.APlayer;
import no.chess.web.model.game.AgamePiece;
import no.chess.web.model.game.ChessFolKnowledgeBase;
import no.chess.web.model.game.GroundGameAction;
import no.chess.web.model.game.GroundGameState;
import no.chess.web.model.game.KnowledgeBuilder;
import no.function.FunctionContect;
import no.function.FunctionExecutor;
import no.games.chess.search.nondeterministic.GameAction;

/**
 * ActionSelector - is created new for every new action state
 * This object selects the best available action by testing a number of various rules in the kb
 * The action selector is used to find the best move based on a move chosen by the opponent.
 * The opponent move creates a new kb' and the Action selector is created and run for every new move by the opponent. 
 * 
 * The Action Selecter works with the following priorities:
 * PRIORITET 0 DEFEND_THREATENED Redde ubeskyttede brikker i fare (Unngå bukk)
 * PRIORITET 1 MIDGAME_TACTIC_FORK Skape direkte dobbelttangrep (vinne materiell)
 * PRIORITET 2 MIDGAME_TACTIC_PIN Etablere bindinger mot tunge offiserer
 * PRIORITET 3 DEVELOP_MINOR & PAWN_ENABLER Få uutviklede brikker ut / åpne diagonaler
 * PRIORITET 4 MIDGAME_POSITIONAL Sentrumskontroll, aktive felt, manøvrering
 * MIDGAME_TACTIC_FORK and MIDGAME_TACTIC_PIN are now part of DEFEND_THREATENED (15.10.26)
 * @author olufj
 */
public class ActionSelector {
	private final FunctionContect functionContext;
	private List<GroundGameAction> relevantActions;
	private List<GameAction> actions;
	private ChessFolKnowledgeBase testKB; // The cloned knowledge base after a move
	private GroundGameState gameState;
	private GroundGameAction determinedAction = null; // This action is set when a planning procedure takes place from result(s.a) and GroundGameAction.performAction. (The testEnd procedure)
	private GroundGameAction chosenAction = null;	// This action is current selected action for this run of the action selector
	private GroundGameAction firstAction = null; // This Action is set when the planning procedure is to take place: firstAction is set when Player has found a respons to an opponent move, and the move has no context
	private String outputFileName =  "actionselection";
	private PrintWriter writer =  null;
	private FileWriter fw =  null;
	private GroundGameAction defenderAction = null;// Satt dersom en brikke må flyttes fordi den er under angrep 
	private List<GroundGameAction> threatenedPieces;
	private Map<String,AgamePiece>mythreatenedPieces = null; // Contains pieces that are threatened by the opponent
	private Map<String,Position>threadenedPositions = null; // Contains the positions of these pieces.
	public ActionSelector(FunctionContect functionContext, List<GroundGameAction> relevantActions,GroundGameState gameState) {
		super();
		this.functionContext = functionContext;
		this.relevantActions = relevantActions;
		this.gameState = gameState;
		actions = new ArrayList<GameAction>();
		for (GroundGameAction action:relevantActions) {
			actions.add(action);
		}
		threatenedPieces = new ArrayList<GroundGameAction>();
		registerFunctions();
		String catalog = KnowledgeBuilder.getFileCatalog();
	    String filename = catalog + outputFileName+".txt";
		try {
			fw = new FileWriter(filename, true);
		} catch (IOException e1) {

			e1.printStackTrace();
		}
	    writer = new PrintWriter(new BufferedWriter(fw));
		writer.println("\nThe Action selector for "+gameState.getGamestateId()+ " state and action");
	}

	public Map<String, AgamePiece> getMythreatenedPieces() {
		return mythreatenedPieces;
	}

	public void setMythreatenedPieces(Map<String, AgamePiece> mythreatenedPieces) {
		this.mythreatenedPieces = mythreatenedPieces;
	}

	public Map<String, Position> getThreadenedPositions() {
		return threadenedPositions;
	}

	public void setThreadenedPositions(Map<String, Position> threadenedPositions) {
		this.threadenedPositions = threadenedPositions;
	}

	public GroundGameAction getFirstAction() {
		return firstAction;
	}

	public void setFirstAction(GroundGameAction firstAction) {
		this.firstAction = firstAction;
	}

	public GroundGameAction getDefenderAction() {
		return defenderAction;
	}

	public void setDefenderAction(GroundGameAction defenderAction) {
		this.defenderAction = defenderAction;
	}

	public List<GroundGameAction> getThreatenedPieces() {
		return threatenedPieces;
	}

	public void setThreatenedPieces(List<GroundGameAction> threatenedPieces) {
		this.threatenedPieces = threatenedPieces;
	}

	public GroundGameAction getChosenAction() {
		return chosenAction;
	}

	public void setChosenAction(GroundGameAction chosenAction) {
		this.chosenAction = chosenAction;
	}

	public GroundGameAction getDeterminedAction() {
		return determinedAction;
	}

	public void setDeterminedAction(GroundGameAction determinedAction) {
		if(this.determinedAction == null)
			this.determinedAction = determinedAction;
	}

	public ChessFolKnowledgeBase getTestKB() {
		return testKB;
	}

	public void setTestKB(ChessFolKnowledgeBase testKB) {
		this.testKB = testKB;
	}

	public void fillSelectors() {
		for (int i=0;i<KnowledgeBuilder.getTactics().size();i++ ) {
			String key = KnowledgeBuilder.getTactics().get(i);
		}
    }
    /**
     * registerFunctions
     * This method register executor functions
     */
    public void registerFunctions() {
		MidGamePositional mexec = new MidGamePositional(gameState.getKnowledgeBase(),gameState,actions); //Midgamepositional executor
		String key = mexec.getKey();
		functionContext.register(key, mexec); // Register mid game positional
		APlayer player = gameState.getPlayer();
		APlayer opponent = gameState.getOpponent();
		DevelopMinorExecutor devmexec = new DevelopMinorExecutor(player,opponent,gameState.getKnowledgeBase(),actions); // Develop minor executor
		functionContext.register(devmexec.getMyKey(), devmexec); // Register develop minor
		PawnStructureExecutor pawnStructurexec = new PawnStructureExecutor(gameState.getKnowledgeBase(),actions); //The Pawn structure executor
		functionContext.register(pawnStructurexec.getKey(), pawnStructurexec);// Register pawn structure
		DirectMinorMoveExecutor directExecutor = new DirectMinorMoveExecutor(gameState.getKnowledgeBase(),actions,player.getMygamePieces()); // DirectMinor Move executor IKKE I BRUK????
		functionContext.register(directExecutor.getKey(), directExecutor);
		DefendThreatenedPieceExecutor defenderExecutor = new DefendThreatenedPieceExecutor(gameState); // Defend threatened piece executor
		functionContext.register(defenderExecutor.getMyKey(), defenderExecutor); // Register defender executor
    }
    /**
     * registerFunctions
     * This method register executor functions with a cloned KB
     */
    public void registernewFunctions() {
		MidGamePositional mexec = new MidGamePositional(testKB,gameState,actions); //Midgamepositional executor
		String key = mexec.getKey();
		functionContext.register(key, mexec); // Register mid game positional
		APlayer player = gameState.getPlayer();
		APlayer opponent = gameState.getOpponent();
		DevelopMinorExecutor devmexec = new DevelopMinorExecutor(player,opponent,testKB,actions);// Develop minor executor
		functionContext.register(devmexec.getMyKey(), devmexec); // Register develop minor
		PawnStructureExecutor pawnStructurexec = new PawnStructureExecutor(testKB,actions); //The Pawn structure executor
		functionContext.register(pawnStructurexec.getKey(), pawnStructurexec);// Register pawn structure
		DirectMinorMoveExecutor directExecutor = new DirectMinorMoveExecutor(testKB,actions,player.getMygamePieces());// DirectMinor Move executor IKKE I BRUK????
		functionContext.register(directExecutor.getKey(), directExecutor);
		DefendThreatenedPieceExecutor defenderExecutor = new DefendThreatenedPieceExecutor(gameState);// Defend threatened piece executor
		defenderExecutor.setKb(null);
		defenderExecutor.setKb(testKB); // Med ny KB
		functionContext.register(defenderExecutor.getMyKey(), defenderExecutor); // Register defender executor
    }
 
    /**
     * selectBestAction
     * This method selct the best action to take based on information from the kb
     * The following executors are at present (15.10.26) available:
     * The defend threatened piece executor
     * The develop minor executor
     * The pawn structure executor
     * The midgame positional executor
     * @return - The best available GroundGameAction
     */
    public GroundGameAction selectBestAction() {
        String midGameFork = KnowledgeBuilder.getMidgameTacticFork();
        String midGamePin = KnowledgeBuilder.getMidgameTacticPin();
        String midGamePos = KnowledgeBuilder.getMidgamePositional(); // Finnes
        String devPiece = KnowledgeBuilder.getDevelopPiece(); // Finnes
        String pawnenabler = KnowledgeBuilder.getPawnEnabler(); // Finnes
        String defender = KnowledgeBuilder.getDefendthreatenedpiece(); // Finnes
        GroundGameAction selectedAction = null;
        int maxScore = 0;
        int firstScore = 0;
//        firstAction = relevantActions.get(0);
        String firstName = "x";
        if (firstAction != null)
        	firstName = firstAction.getActionSchema().getName();
        if(firstAction != null)// firstAction is set when Player has found a respons to an opponent move, and the move has no context
        	firstScore = firstAction.getValuePoints();
        FunctionExecutor defenderExec = functionContext.get(defender);
        DefendThreatenedPieceExecutor defend = (DefendThreatenedPieceExecutor)defenderExec;
        if (defenderExec != null ) {
        	writer.println("DefenderExecutor searching for threats");
        	GroundGameAction defenderMove = (GroundGameAction) defenderExec.execute(); 
        	if (defenderMove != null ) {
        		selectedAction = defenderMove;
        		chosenAction = defenderMove;
        		String chosenName = chosenAction.getActionSchema().getName();
        		String determinedName = "";
        		if (determinedAction != null) {
        			determinedName = determinedAction.getActionSchema().getName();
        			if (determinedName.equals(chosenName)) {
        				writer.println("DefenderExecutor found same action "+determinedName);
        			}
        		}
        		if (chosenAction.getValuePoints()> maxScore)
        			maxScore = chosenAction.getValuePoints();
            	writer.println("DefenderExecutor "+chosenAction.toString()+ "Score "+maxScore);
        	}

        	if(defend.isThreats() && selectedAction != null) {
        		defenderAction = selectedAction;
        		threatenedPieces.add(defenderAction);
        		gameState.setThreatened(true);
        		writer.println("DefenderExecutor piece under attack "+selectedAction.getActionSchema().getName());
                writer.flush();
        		return selectedAction;
        	}
        }
        
        // 1. PRIORITET 1: Taktisk Gaffel (MIDGAME_TACTIC_FORK) OBS: Lagt inn i defender executor (15.10.26)
        FunctionExecutor forkExecutor = functionContext.get(midGameFork);
        if (forkExecutor != null) {
        	int forkscore = 0;
            GroundGameAction forkMove = (GroundGameAction) forkExecutor.execute();
            if (forkMove != null) {
            	selectedAction =  forkMove; // Hvis en gaffel er mulig, GJØR DEN!
            	if (forkMove.getValuePoints()> maxScore) {
            		chosenAction = selectedAction;
            	}
            	forkscore = selectedAction.getValuePoints();
            	String forkname = selectedAction.getActionSchema().getName();
            	if(forkname.equals(firstName))
            		forkscore = 0;
            }
         	writer.println("ForkExecutor "+ "Score "+forkscore);
        }

        // 2. PRIORITET 2: Taktisk Binding (MIDGAME_TACTIC_PIN) OBS: Lagt inn i defender executor (15.10.26)
        FunctionExecutor pinExecutor = functionContext.get(midGamePin);
        if (pinExecutor != null) {
            GroundGameAction pinMove = (GroundGameAction) pinExecutor.execute();
            int pinscore = 0;
            if (pinMove != null) {
                selectedAction = pinMove; // Hvis en binding er mulig, GJØR DEN!
                if (pinMove.getValuePoints()> maxScore) {
                	chosenAction = selectedAction;
                }
                pinscore = selectedAction.getValuePoints();
            	String pinname = selectedAction.getActionSchema().getName();
            	if(pinname.equals(firstName))
            		pinscore = 0;
            }
        	writer.println("PinExecutor "+ "Score "+pinscore);
        }
        FunctionExecutor devPieceExec = functionContext.get(devPiece);
        if (devPieceExec != null) {
        	writer.println("Attempting DevelopExecutor ");
        	DevelopMinorExecutor developMinor = (DevelopMinorExecutor)devPieceExec;
        	developMinor.setDeterminedAction(determinedAction);
            GroundGameAction devMove = (GroundGameAction) developMinor.execute();
            if (devMove != null) {
                selectedAction = devMove; // Hvis en brikke ikke er utviklet, GJØR DEN!
//    	       	writer.println("DevelopExecutor "+selectedAction.toString()+ "Score "+devMove.getValuePoints());
            	int devscore = selectedAction.getValuePoints();
            	String devname = selectedAction.getActionSchema().getName();
            	if(devname.equals(firstName))
            		devscore = 0;
         		if (devscore> maxScore) {
        			maxScore = devMove.getValuePoints();
                    chosenAction = devMove;
        	       	writer.println("DevelopExecutor chosen "+chosenAction.toString()+ "Score "+maxScore);

        		}
            }
        }
        FunctionExecutor pawnEnabler = functionContext.get(pawnenabler);
        if(pawnEnabler != null) {
        	PawnStructureExecutor pawnStructurexec = (PawnStructureExecutor)pawnEnabler;
        	GroundGameAction pawnMove = (GroundGameAction) pawnStructurexec.execute();
        	writer.println("Attempting PawnExecutor ");
        	if(pawnMove != null) {
        		selectedAction = pawnMove;
      	       	writer.println("PawnExecutor "+selectedAction.toString()+ "Score "+pawnMove.getValuePoints());
        		if (pawnMove.getValuePoints()> maxScore) {
        			maxScore = pawnMove.getValuePoints();
                    chosenAction = pawnMove;
        	       	writer.println("PawnExecutor chosen: "+chosenAction.toString()+ "Score "+maxScore);
        		}
         	}
        }
        // 3. PRIORITET 3: Posisjonell vurdering (MIDGAME_POSITIONAL)
        FunctionExecutor positionalExecutor = functionContext.get(midGamePos);
        if (positionalExecutor != null && selectedAction == null) {
        	writer.println("Attempting Positional Executor ");
        	MidGamePositional positionalExec = (MidGamePositional)positionalExecutor;
        	positionalExec.setDeterminedAction(determinedAction);
        	GroundGameAction posMove = (GroundGameAction) positionalExecutor.execute();
            if (posMove != null) {
                selectedAction = posMove; // Velg det posisjonelt beste trekket (sentrum, mobilitet)
            	int midscore = selectedAction.getValuePoints();
            	String midname = selectedAction.getActionSchema().getName();
            	if(midname.equals(firstName))
            		midscore = 0;
        		if (posMove.getValuePoints()> maxScore) {
        			maxScore = posMove.getValuePoints();
                    chosenAction = posMove;
        	       	writer.println("Pos Executor chosen "+chosenAction.toString()+ "Score "+maxScore);
  
        		}
             }
        }
        if(selectedAction == null) {
        	selectedAction =  relevantActions.get(0);
        	chosenAction = selectedAction;
        	writer.println("From relevant actions "+chosenAction.toString());
        }
        if (firstScore > maxScore)
        	chosenAction = firstAction;
        // Fallback: Hvis ingen executor ga utslag, returner det første lovlige trekket
        writer.flush();
        return chosenAction;
    }
}
