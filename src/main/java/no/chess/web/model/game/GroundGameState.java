package no.chess.web.model.game;

import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import aima.core.logic.fol.parsing.ast.AtomicSentence;
import aima.core.logic.fol.parsing.ast.Sentence;
import aima.core.logic.fol.kb.data.Literal;
import aima.core.logic.planning.ActionSchema;
import no.chess.web.model.Position;
import no.chess.web.model.game.strategy.ActionSelector;
import no.chess.web.model.game.strategy.DevelopMinorExecutor;
import no.chess.web.model.game.strategy.DirectMinorMoveExecutor;
import no.chess.web.model.game.strategy.MidGamePositional;
import no.chess.web.model.game.strategy.TargetMoveExecutor;
import no.function.FunctionContect;
import no.games.chess.GamePiece;
import no.games.chess.search.nondeterministic.ChessPercept;
import no.games.chess.search.nondeterministic.GameAction;
import no.games.chess.search.nondeterministic.GameState;

/**
 * GroundGameState
 * This is a subclass of the GameState.
 * Revised 26.01.26:
 * A ground game state contains the FOLKnowledgebase representing the state of the game.
 * An action schema is given the Name of action (pieceName+"_"+toPosit)
 * Lifted action schemas are created by the perceptor with parameters in the following order:
 * Startpos, Piecename, Newpos, Piecetype, or null. A fifth parameter "pawn" is added signaling a pawn strike, or "castle" signaling castling with king
 * Lifted action schemas represent goal formulations.
 * 
 * @author oluf
 *
 */
public class GroundGameState extends GameState {
	private APlayer player;
	private APlayer opponent;
	private int moveNr;
	private int noofplayerActions = 0;
	private int noofopponentActions = 0;
	private int noofplayerinactive = 0;
	private int noofopponentinactive = 0;
	private int noofLostpieces;
	private int noofoppremovedPieces;
	private int noofActions;
	private APerceptor thePerceptor = null;

	private String outputFileName =  "gamestate";
	private String stateId;
	private PrintWriter writer =  null;
	private FileWriter fw =  null;
	private ThePeas peas = null;
    private List<Position> positionList = null; // The original HashMap of positions as a list
	private ChessFolKnowledgeBase knowledgeBase;// This represent the state of the game
	private ChessFolKnowledgeBase testKB; // The cloned knowledge base after a move
	private HashMap<String,ApieceMove> myMoves;
	private List<GroundGameAction> myActions;
	private List<AgamePiece>myinactivePieces;
	private HashMap<String,ApieceMove> oppMoves;
	private List<AgamePiece>oppinactivePieces;
	private List<AgamePiece> mylostPieces;
	private List<AgamePiece> opponentremovedPieces;
	private List<ActionSchema> opponentActions; // The list of action schemas available to the opponent
	private List<GroundGameAction> opponentGameActions;
	private List<GroundGameAction> relevantActions; // This list contains actions which are relevant for this state based on query to knowlewdge base and the evaluation function
	private HashMap<String,GroundGameAction> relevantMapActions;
	private ActionSchema opponentAction = null; // This action schema shows a possible chosen opponent action
	private GroundGameAction myAction = null; // designated gameAction for this state
	private GroundGameAction oppAction = null; // Designated opponent action for this state. It is set by the performAction method of the gameAction (the result function).
	private FunctionContect functionRegistrar = null;
	private double heuristicScore; // Verdien beregnet ut fra fakta i KB
	private boolean newState = false; // A temporary flag
	private boolean contextFound = false; // True when a move context is found - a move is determined
	private boolean openingFound = false; // True when opening is performed
	private boolean chosenState = false; // A flag to determine if this is the end state - the chosen state
	private String chosenAction = null; // The id of the chosen action after call to the evaluation function
	private GroundGameAction nextAction = null; // The next action in case it is not the goal action
	private ApieceMove lastOpponentmove = null;
	private ActionSelector actionSelector = null;
	private GroundGameAction determinedAction = null; // This action is set when a planning procedure takes place from result(s.a) and GroundGameAction.performAction. (The testEnd procedure)
	private GroundGameAction firstAction = null; // THis action is set when the game state is created after an opponent move !!
	// And thus the determinedAction is the action found to be best for this state
	private String theState = ""; // Used to hold the statistics of this state
	/**
	 * Basic Constructor
	 * @param gamePiece
	 * @param actionSchema
	 */
	public GroundGameState() {
		super();
		String catalog = KnowledgeBuilder.getFileCatalog();
	    String filename = catalog + outputFileName+".txt";
		try {
			fw = new FileWriter(filename, true);
		} catch (IOException e1) {

			e1.printStackTrace();
		}
	    writer = new PrintWriter(new BufferedWriter(fw));

	}

	/**
	 * This constructor is used when a state is created from the performAction method of GameAction
	 * which again is called from the orSearch method when the problem testGoal function for a chosen state returns false.
	 * This GameAction represent a move by the opponent. So this new GameState is a result of an opponent move
	 * As defined:
	 * For å bruke søkemotoren til å lage en plan, må du definere en Results-funksjon som simulerer nondeterminismen:
	 * Modellering av "Results(s, a)":
	 * Når agenten (Hvit) utfører handlingen $a$:
	1. Transition: Utfør trekket $a$ på brettet.
	2. Opponent's Turn: Identifiser alle lovlige trekk for Sort ($m_1, m_2, ..., m_n$).
	3. State Set: Generer en ny GAmeState og KB for hvert av Sorts mulige svar.
	4. Output: Funksjonen returnerer en liste over disse KB-ene.
	
	 * @param player - the player of the game
	 * @param opponent - the opponent
	 * @param moveNr - the movenumber before opponent move
	 * @param kb the revised knowledge base
	 * @param thePerceptor
	 * @param actionSchemas - the list of available action schemas for player  
	 * @param actionSchema - The chosen actionschema from opponent
	 */
	public GroundGameState(APlayer player,APlayer opponent, int moveNr, ChessFolKnowledgeBase kb,APerceptor thePerceptor, List<ActionSchema> actionSchemas,List<ActionSchema> opponentactionSchemas,List<Position> positions,ActionSchema actionSchema) {
		super(thePerceptor, actionSchemas);
		this.thePerceptor = thePerceptor;
		String catalog = KnowledgeBuilder.getFileCatalog();
	    this.opponentAction = actionSchema; // A legal move available to the opponent - This state is the result of this opponent action
	    this.parentopponentAction = actionSchema;
	    myActions = new ArrayList<GroundGameAction>(); // Moved from GameState
	    actions = new ArrayList<GameAction>();
	    opponentGameActions = new ArrayList<GroundGameAction>();   
	    relevantActions = this.thePerceptor.getRelevantActions();
	    relevantMapActions = this.thePerceptor.getRelevantMapActions();
//	    relevantActions = new ArrayList<GroundGameAction>();
//	    relevantMapActions = new HashMap<String,GroundGameAction>();
		this.player = player;
		this.opponent = opponent;
		this.moveNr = moveNr;
		this.actionSchemas = actionSchemas;
		this.positionList = positions;
		this.opponentActions =  opponentactionSchemas;
		this.knowledgeBase = kb; // The revised kb as a result of the oponent action
		noofActions = actionSchemas.size();
		stateId = "S"+Integer.toString(moveNr);	
		gamestateId = stateId +"_" + actionSchema.getName(); //myAction.getActionSchema().getName(); The state id after an opponent action
	    String filename = catalog + outputFileName+stateId+".txt";
		try {
			fw = new FileWriter(filename, true);
		} catch (IOException e1) {

			e1.printStackTrace();
		}
	    writer = new PrintWriter(new BufferedWriter(fw));
//		writer.println("\n-- New state after opponent action "+actionSchema.getName()+ " --");
		KnowledgeBuilder.fillTactics();
		functionRegistrar = new FunctionContect();
		theState = theState + "\n-- New state after opponent action "+ actionSchema.getName()+ " --";
		newState = true; // New state must be set when correct action is found based on what opponent has available and the evaluation score
		goalState = true;
		produceActions();
	    actions.addAll(relevantActions);
		for (int i=0;i<KnowledgeBuilder.getTactics().size();i++ ) {
			String key = KnowledgeBuilder.getTactics().get(i);
			registerFunctions(key);
		}
		actionSelector = new ActionSelector(functionRegistrar,relevantActions,this);
		actionSelector.setTestKB(knowledgeBase);
		actionSelector.setMythreatenedPieces(thePerceptor.getThreatenedPieces());
		actionSelector.setThreadenedPositions(thePerceptor.getThreadenedPositions());
//		actionSelector.setFirstAction(this.thePerceptor.getFirstAction());

//		evaluateScore(); // Produces a possible action for this state
		evaluateGamescore();
//		setStatestatistics(); // Produces statistics for this state MUST set this.action based on statistics

		
	    // All states produced get the same preferred game action from the evaluation function
//		writer.flush();
/*
 * To do:
 * Find which opponent piece is active in the given action schema
 * How do this action influence the heuristic score?	    
 */
	}

	/**
	 * The main Constructor - used when the GameState is created for the first time
	 * @param player - The player of the game
	 * @param opponent - THe opponent of the game
	 * @param moveNr - The current move number
	 * @param thePerceptor
	 * @param kb - Fol knowlwedge base representing the state of the game
	 * @param actionSchemas These are all available action schemas for this state
	 */
	public GroundGameState(APlayer player,APlayer opponent, int moveNr, APerceptor thePerceptor, ChessFolKnowledgeBase kb,List<ActionSchema> actionSchemas,List<ActionSchema> opponentactionSchemas,List<Position> positions) {
		super();
		this.player = player;
		this.opponent = opponent;
		this.moveNr = moveNr;
		this.thePerceptor = thePerceptor;
		this.knowledgeBase = kb;
		this.actionSchemas = actionSchemas;
		this.positionList = positions;
		this.opponentActions =  opponentactionSchemas;
		noofActions = actionSchemas.size();
		stateId = "S"+Integer.toString(moveNr);
		String catalog = KnowledgeBuilder.getFileCatalog();
//	    stateId = pieceName+"_"+posName;
//	    stateId = this.actionSchema.getName();
	    String filename = catalog + outputFileName + ".txt";
		try {
			fw = new FileWriter(filename, true);
		} catch (IOException e1) {

			e1.printStackTrace();
		}
	    writer = new PrintWriter(new BufferedWriter(fw));
		writer.println("\nThe main contructor");
		functionRegistrar = null; 
		functionRegistrar = new FunctionContect();
		KnowledgeBuilder.fillTactics();
	    myActions = new ArrayList<GroundGameAction>();
	    actions = new ArrayList<GameAction>();
	    opponentGameActions = new ArrayList<GroundGameAction>();
	    relevantActions = this.thePerceptor.getRelevantActions();
	    relevantMapActions = this.thePerceptor.getRelevantMapActions();
//	    relevantActions = new ArrayList<GroundGameAction>();
//	    relevantMapActions = new HashMap<String,GroundGameAction>();
	    String main = "Player move";
	    if (chosenAction != null) {
	    	main = chosenAction;
	    }
	    	
		gamestateId = stateId + "_" + main; //myAction.getActionSchema().getName(); The state id after an opponent action
	    produceActions();
		for (int i=0;i<KnowledgeBuilder.getTactics().size();i++ ) {
			String key = KnowledgeBuilder.getTactics().get(i);
			registerFunctions(key);
		}
	    setStatestatistics();
	    actions.addAll(relevantActions);
		actionSelector = new ActionSelector(functionRegistrar,relevantActions,this);// Create the action selector
		actionSelector.setTestKB(knowledgeBase);
		actionSelector.setMythreatenedPieces(thePerceptor.getThreatenedPieces());
		actionSelector.setThreadenedPositions(thePerceptor.getThreadenedPositions());
//	    stateStatisics();	
//	    actions.addAll(relevantActions);
		evaluateScore();
	//    checkKb("CONTROLCENTER(a,b)");

//		writer.flush();
	}
	
	public GroundGameAction getFirstAction() {
		return firstAction;
	}

	public void setFirstAction(GroundGameAction firstAction) {
		this.firstAction = firstAction;
	}

	public GroundGameAction getDeterminedAction() {
		return determinedAction;
	}

	public void setDeterminedAction(GroundGameAction determinedAction) {
		this.determinedAction = determinedAction;
	}

	public String getChosenAction() {
		return chosenAction;
	}

	public void setChosenAction(String chosenAction) {
		this.chosenAction = chosenAction;
	}

	public ApieceMove getLastOpponentmove() {
		return lastOpponentmove;
	}

	public void setLastOpponentmove(ApieceMove lastOpponentmove) {
		this.lastOpponentmove = lastOpponentmove;
	}

	public GroundGameAction getNextAction() {
		return nextAction;
	}

	public void setNextAction(GroundGameAction nextAction) {
		this.nextAction = nextAction;
	}

	public ChessFolKnowledgeBase getTestKB() {
		return testKB;
	}

	public void setTestKB(ChessFolKnowledgeBase testKB) {
		this.testKB = testKB;
	}

	public boolean isOpeningFound() {
		return openingFound;
	}

	public void setOpeningFound(boolean openingFound) {
		this.openingFound = openingFound;
	}

	public boolean isChosenState() {
		return chosenState;
	}

	public void setChosenState(boolean chosenState) {
		this.chosenState = chosenState;
	}

	public List<GroundGameAction> getRelevantActions() {
		return relevantActions;
	}
	/**
	 * registerFunctions
	 * This function register all relevant TargetMoveExecutors
	 * @param key
	 */
	public void registerFunctions(String key) {
		TargetMoveExecutor exec = new TargetMoveExecutor("", relevantActions);
		int noOfa = relevantActions.size();
		functionRegistrar.register(key, exec);
		writer.println("Registered Move Executor with key "+key+ " number of actions "+noOfa);
	}
	/**
	 * gettheRelavantActions
	 * This method returns only relevant actions that has been given a valuepoint
	 * (See selectecBerstAction Actionselector) 
	 * @return
	 */
	public List<GameAction> gettheRelavantActions(){
		List<GameAction> superList = relevantActions.stream()
			    .map(GameAction.class::cast)
			    .toList();
		return superList;
	
	}
	/**
	 *  getActions()
	 *  Called by the getAction method of the nondeterminstic problem
	 *	@return A list of game actions relevant for the player to this state
	 */
	public List<GameAction> getActions(){
		return  gettheRelavantActions();
	}
	public void setRelevantActions(List<GroundGameAction> relevantActions) {
		this.relevantActions = relevantActions;
	}

	public HashMap<String, GroundGameAction> getRelevantMapActions() {
		return relevantMapActions;
	}

	public void setRelevantMapActions(HashMap<String, GroundGameAction> relevantMapActions) {
		this.relevantMapActions = relevantMapActions;
	}

	public GroundGameAction getMyAction() {
		return myAction;
	}

	public void setMyAction(GroundGameAction myAction) {
		this.myAction = myAction;
	}

	public GroundGameAction getOppAction() {
		return oppAction;
	}

	public void setOppAction(GroundGameAction oppAction) {
		this.oppAction = oppAction;
//		gamestateId = null;
//		gamestateId = stateId + oppAction.getActionSchema().getName();
		
	}

	public List<Position> getPositionList() {
		return positionList;
	}

	public void setPositionList(List<Position> positionList) {
		this.positionList = positionList;
	}

	public List<ActionSchema> getOpponentActions() {
		return opponentActions;
	}

	public void setOpponentActions(List<ActionSchema> opponentActions) {
		this.opponentActions = opponentActions;
	}

	public ChessFolKnowledgeBase getKnowledgeBase() {
		return knowledgeBase;
	}

	public void setKnowledgeBase(ChessFolKnowledgeBase knowledgeBase) {
		this.knowledgeBase = knowledgeBase;
	}

	public void determineSchema() {
		for (ActionSchema actionSchema:actionSchemas) {
			myAction.getActionSchema();
		}
	}
	/**
	 * produceActions
	 * This method produces a ground game action for every available action schema
	 * both for the player and the opponent
	 * TO-DO:
	 * Create a method to choose the ? best actions for the player and the opponent
	 */
	public void produceActions() {
		List<AgamePiece> pieces = player.getMygamePieces();
		relevantMapActions.clear();
		relevantActions.clear();
		for (ActionSchema actionSchema:actionSchemas) {
			String name = actionSchema.getName();
			String p = KnowledgeBuilder.extractString(name,'_',0);
			AgamePiece gpiece =  (AgamePiece) pieces.stream().filter(c -> c.getMyPiece().getOntlogyName().contains(p)).findAny().orElse(null);
			GroundGameAction gameAction = new GroundGameAction(gpiece,actionSchema,this);
			String pos = KnowledgeBuilder.extractString(name,'_',-1);
			String actionId =  gpiece.getMyPiece().getOntlogyName() + "_" + pos;
			relevantMapActions.put(actionId, gameAction);
			actions.add(gameAction);
			relevantActions.add(gameAction);
		}
		List<AgamePiece> opponentpieces = opponent.getMygamePieces();
		for (ActionSchema actionSchema:opponentActions) {
			String name = actionSchema.getName();
			String oppActionName = null;
			String p = KnowledgeBuilder.extractString(name,'_',0);
			if(opponentAction != null) {
				oppActionName = opponentAction.getName();
			}
			boolean addSchema = oppActionName != null && oppActionName.equals(name);
			if(!addSchema) {
				AgamePiece gpiece =  (AgamePiece) opponentpieces.stream().filter(c -> c.getMyPiece().getOntlogyName().contains(p)).findAny().orElse(null);
				GroundGameAction gameAction = new GroundGameAction(gpiece,actionSchema,this);
				opponentGameActions.add(gameAction);
			}
		}
	}
	/**
	 * checkKb
	 * This method queries the FOL knowledge base
	 * It is called from the evaluateScore method
	 * @param query The query to ask the knowledge base
	 * If the query has an answer then, the answer contains a number of objects - a piece and its position
	 * @return The single string object from the KB if it is a single answer
	 */
	public String checkKb(String query) {
		String ret = "x";
		List<AgamePiece> pieces = player.getMygamePieces();
		writer.println("The query is "+query);
		List<String> answer = knowledgeBase.checkQuery(query);
		if (answer != null && answer.size() == 1) {
			ret = answer.get(0);
		}
//		List <String> forwardanswer = folKb.forwardcheckQuery(query);
		AgamePiece gpiece = null;
		Position pos = null;
		boolean mypiece = false; // OBS - no ground action produced !!!
		GroundGameAction groundAction = null;
		for (String p: answer) {
			writer.println("The backward chain object is "+p);
			if (!mypiece)
				gpiece =  (AgamePiece) pieces.stream().filter(c -> c.getMyPiece().getOntlogyName().contains(p)).findAny().orElse(null);
			pos = (Position) positionList.stream().filter(ps -> ps.getPositionName().contains(p)).findAny().orElse(null);

			if (gpiece != null) {
				writer.println("And the piece is "+gpiece.getMyPiece().getOntlogyName());
				mypiece = true;
			}
			if (pos != null && mypiece) {
				String posName = pos.getPositionName();
//				relevantMapActions.clear();
				for (GameAction action:actions) {
					AgamePiece piece = (AgamePiece) action.getGamePiece();
					if(gpiece == piece) {
						groundAction = (GroundGameAction)action;
						if(groundAction.getEndPos().equals(posName)) {
							relevantActions.add(groundAction);
							AgamePiece thePiece = (AgamePiece) groundAction.getGamePiece();
							String actionId =  thePiece.getMyPiece().getOntlogyName() + "_" + pos.getPositionName();
							relevantMapActions.put(actionId, groundAction);
							writer.println("And the position is "+pos.getPositionName()+" and the action id is "+actionId);
						}
	
					}
				}
				mypiece = false; // OBS - no ground action produced !!!
			}
		}
//		writer.flush();
		return ret;
		/*  
		 * for (String p: forwardanswer) {
		 * writer.println("The forward chain object is "+p); }
		 */
	}

	/**
	 * createAction
	 * This method creates an initial action based on the current state.
	 * 
	 * @return a Game action based on the current state
	 */
	public GameAction createAction() {
		return myAction;
	}
	
	public boolean isContextFound() {
		return contextFound;
	}

	public void setContextFound(boolean contextFound) {
		this.contextFound = contextFound;
	}

	public PrintWriter getWriter() {
		return writer;
	}

	public void setWriter(PrintWriter writer) {
		this.writer = writer;
	}

	public List<GroundGameAction> getOpponentGameActions() {
		return opponentGameActions;
	}

	public void setOpponentGameActions(List<GroundGameAction> opponentGameActions) {
		this.opponentGameActions = opponentGameActions;
	}


	public List<GroundGameAction> getMyActions() {
		return myActions;
	}

	public void setMyActions(List<GroundGameAction> myActions) {
		this.myActions = myActions;
	}

	public String getStateId() {
		return stateId;
	}

	public void setStateId(String stateId) {
		this.stateId = stateId;
	}


	public APlayer getPlayer() {
		return player;
	}

	public void setPlayer(APlayer player) {
		this.player = player;
	}

	public APlayer getOpponent() {
		return opponent;
	}

	public void setOpponent(APlayer opponent) {
		this.opponent = opponent;
	}

	public APerceptor getThePerceptor() {
		return thePerceptor;
	}

	public void setThePerceptor(APerceptor thePerceptor) {
		this.thePerceptor = thePerceptor;
	}

	public ThePeas getPeas() {
		return peas;
	}

	public void setPeas(ThePeas peas) {
		this.peas = peas;
	}
	
	public int getMoveNr() {
		return moveNr;
	}

	public void setMoveNr(int moveNr) {
		this.moveNr = moveNr;
	}
	public void stateStatisics() {
		writer.println("Statistics for "+ stateId);
		writer.println("Heuristic score "+heuristicScore);
		writer.println("Total no of moves player "+noofplayerActions);
		writer.println("Total no of inactive player pieces "+noofplayerinactive);
		writer.println("Total no of moves opponent "+noofopponentActions);
		writer.println("Total no of inactive opponent pieces "+noofopponentinactive);
		writer.println("Total no of lost player pieces "+noofLostpieces);
		writer.println("Total no of taken opponent pieces "+noofoppremovedPieces);
		writer.println("Total no of available actions "+noofActions);
		if (this.actionSchema != null) {
			List<Literal> literals = this.actionSchema.getEffects();
			writer.println("Effects ");
			for (Literal l:literals) {
				writer.println(l.toString());
			}
		}
//		writer.println("Relevant Actions available to player");
//		List<GameAction> groundActions = actions;
		/*
		 * for (GameAction action:relevantActions) { GroundGameAction localAction =
		 * (GroundGameAction)action; writer.println(localAction.toString()); }
		 * writer.println("Actions available to opponent"); for (GroundGameAction
		 * action:opponentGameActions) { writer.println(action.toString()); }
		 */
		writer.println("********* end statistics **********");
		theState = "Statistics for "+ stateId +"\n"+"Total no of moves player "+String.valueOf(noofplayerActions);
	}
	public void setStatestatistics() {
		myMoves = player.getMyMoves();
		myinactivePieces = player.getInactivePieces();
		oppMoves = opponent.getMyMoves();
		oppinactivePieces = opponent.getInactivePieces();
		mylostPieces = player.getRemovedPieces();
		opponentremovedPieces = opponent.getRemovedPieces();
		noofLostpieces = mylostPieces.size();
		noofoppremovedPieces = opponentremovedPieces.size();
		noofplayerActions = myMoves.size();
		noofopponentActions = oppMoves.size();
		noofplayerinactive = myinactivePieces.size();
		noofopponentinactive = oppinactivePieces.size();
		if (newState) {
			writer.println("-- New state and statistics ");
		    theState = theState + "\n-- New state and statistics ";
		    stateStatisics();
		}

		
	}
	/**
	 * evaluateGamescore
	 * This method is used when the state is created as a result of an opponent action - when performing the "Results(s, a)" function: 
	 * The performAction method of GameAction. It is called for every possible opponent move
	 */
	public void evaluateGamescore() {
		GroundGameAction lastAction = thePerceptor.getDeterminedAction();
//		relevantMapActions = thePerceptor.getRelevantMapActions();
		GroundGameAction plannedAction = actionSelector.getFirstAction(); // Set when a plan is created (see testEnd)
		relevantMapActions.clear();
		relevantActions.clear();
		if (lastAction != null && actionSelector != null) {
			actionSelector.setDeterminedAction(lastAction); // From the last possible opponent move
	
		}
		if (actionSelector != null) { // Action Selector is always created when the GroundGameState is created
			//							actionSelector.registerFunctions(); Functions are registered when action selector is created
			//			if (determinedAction == null)
			actionSelector.setFirstAction(plannedAction);
			determinedAction = actionSelector.selectBestAction(); // From the next possible opponent move
			if(!actionSelector.getThreatenedPieces().isEmpty()) {
				threatened = true; //Pieces are under threat
			}
			actionSelector.setDeterminedAction(determinedAction);
			myAction = determinedAction;
			thePerceptor.setDeterminedAction(determinedAction);
			thePerceptor.getSuggestedActions().add(myAction);
		}
		if (myAction != null) { // The actionSelector has found an action
			this.action = myAction;
			this.actionSchema = myAction.getActionSchema();
			relevantActions.add(myAction);
			String name = myAction.getActionSchema().getName();
			relevantMapActions.put(name, myAction);
//			thePerceptor.setRelevantMapActions(relevantMapActions);
		}
		if (myAction == null) {	// The actionSelector har failed to find an action
			myAction = relevantMapActions.get("WhitePawn1_a4"); // This is replaced by choice from action Selector or no action - then we create a plan
			this.action = myAction;
			this.actionSchema = myAction.getActionSchema();
			contextFound = true;
		}
	}

	/**
	 * evaluateScore
	 * This method evaluate the score of this state, which then is used to determine if this is the end state
	 * Based on parameters it determines the preferred action of this state
	 * It is called when a new state is created when a new game starts or as a result of an opponent move
	 */
	public void evaluateScore() {
//		relevantMapActions = thePerceptor.getRelevantMapActions();
		int mypieces = player.getMygamePieces().size();
		int opppieces = opponent.getMygamePieces().size();
		int mydiff = mypieces - noofplayerinactive;
		int oppdiff = opppieces - noofopponentinactive;
	
		heuristicScore = mydiff - oppdiff + noofoppremovedPieces - noofLostpieces;
		boolean start = knowledgeBase.isStartPhase(); // No pieces have beeen moved !!
		boolean qOpening = knowledgeBase.existsFact(KnowledgeBuilder.getDEVELOPED(),"WhitePawn4");
		boolean nextStep = knowledgeBase.existsFact(KnowledgeBuilder.getDEVELOPED(),"WhitePawn3"); 
		String openingName = KnowledgeBuilder.getQueenGambit();
		String givenstrategy = KnowledgeBuilder.getStrategyName(); // givenstrategy is a predicate name
		boolean stratflag = knowledgeBase.existsFact(givenstrategy,openingName);
		if(!qOpening && stratflag) {
			writer.println("The strategy is "+openingName);
		}
/*
 * TODO develop further:	This structure determines the query to the knowledge base, and the choice of action	
 */
		if (start) { //OJN 18.05 Test of move number 0 replaced - No opening performed if (!knowledgeBase.checkKB("CONTEXT(x)"))
//			String strategy = checkKb("WANTSTOPLAY(x)");
//			writer.println("The strategy is "+strategy);
//			String query = "DEVELOPED(x)";
//			checkKb(query);
		    checkKb("CONTROLCENTER(a,b)"); // To be enhanced with other queries This call fills the relevantMapActions
		    String actionId = KnowledgeBuilder.getContextMoves().get(openingName);
//		    String actionId = "WhitePawn4" + "_" + "d4"; // If wants to play ? choose the correct action id
		    myAction = relevantMapActions.get(actionId);
			chosenAction = actionId;
			writer.println("Evaluation chosen action id: "+actionId);
			if (myAction != null)
				writer.println("Evaluation chosen action: "+myAction.toString());
			this.action = myAction; 
			this.actionSchema = myAction.getActionSchema();
			openingFound = true;
//			chosenState = true;
		}
		String context = KnowledgeBuilder.getQueenPawncontext();
		if (!openingFound) {  // knowledgeBase.checkKB("CONTEXT(x)")
//			String query = "DEVELOPED(x)";
//			checkKb(query);
			String key = KnowledgeBuilder.generateStrategyKey(this);
//			context = checkKb("CONTEXT(x)"); // This dors not return correct
//			checkKb("CONTEXTMOVE(a,b)");  // Når din getActions()-metode nå spør KB-en: ask("TheoryMove(p, target)"), vil den få ut det trekket som passer til den valgte strategien.
			String actionId = KnowledgeBuilder.getContextMoves().get(key); // OJN 25.5.26 Must find an alterative !! Created by the method createMoveMap
//		    String actionId = "WhitePawn3" + "_" + "c4"; // If context is ?? choose correct action id
		    myAction = relevantMapActions.get(actionId);
			chosenAction = actionId;
			writer.println("The context is " + context + " and evaluation chosen action id: "+actionId+ "\n StrategyKey "+ key);
			if (myAction != null) {
				writer.println("Evaluation chosen action: "+myAction.toString());
				this.action = myAction; 
				this.actionSchema = myAction.getActionSchema();
				contextFound = true; // The action is determined by context
			}
			if (myAction == null) { // No context is found
//				relevantActions.clear();
//				relevantMapActions.clear();
/*
 * New structure added:				
 */
				if (actionSelector != null) { // Action Selector is always created when the GroundGameState is created
//					actionSelector.registerFunctions(); Functions are registered when action selector is created
					if (firstAction == null)
						firstAction = actionSelector.selectBestAction(); // firstAction is set when Player has found a respons to an opponent move, and the move has no context
//					actionSelector.setDeterminedAction(determinedAction);
					myAction = firstAction;
					thePerceptor.setFirstAction(firstAction);
//				if (myAction != null) { // The actionSelector has found an action
					this.action = myAction;
					this.actionSchema = myAction.getActionSchema();
					relevantActions.add(myAction);
					String name = myAction.getActionSchema().getName();
					relevantMapActions.put(name, myAction);
//					contextFound = true; Here we do not rely on context !!
				}


//				contextFound = !relevantActions.isEmpty();
//				if (contextFound && myAction == null) {
				if (myAction == null) {	// The actionSelector har failed to find an action
					myAction = relevantMapActions.get("WhitePawn1_a4"); // This is replaced by choice from action Selector or no action - then we create a plan
					this.action = myAction;
					this.actionSchema = myAction.getActionSchema();
					contextFound = true;
				}
			}

		}
//		writer.println("The context is "+context);		
	}
	/**
	 * determineAction
	 * This method determines if a game action is relevant for this state.
	 * @return
	 */
	public GroundGameAction determineAction(String pieceName,GroundGameAction action) {
		
		return null;
	}
	/**
	 * testEnd
	 * This is the method used by the ChessGoalTest functional interface 
	 * the testGoal method. The testGoal method is called from the Or-search method of the And-OrSearch This is the player's move
	 * A Game Action may return a set of GameStates, each of these states have a value.
	 * If this method returns true then a chosen actionSchema is available together with its initial and goal states.
	 * The action parameter is chosen based on evaluation 
	 * 
	 * @param The player's action Based on this, is this the goal state?
	 * @return true if this is the goal state. This results in an empty plan in the search tree
	 */
	@Override
	public boolean testEnd(GameAction action) {
		GroundGameAction localAction = (GroundGameAction)action;
		testKB = knowledgeBase.cloneOrCopy();
//		testKB.setRuleBuilder(knowledgeBase.getRuleBuilder());
		applyEffects(testKB, localAction);
//		testKB.writeKnowledgebase();
//		writer.flush();
		if ((openingFound || contextFound) && action != null) { // We have a definite action in a context
			writer.println("State testEnd chosen action "+ localAction.getActionSchema().getName());
//			writer.println("State testEnd chosen state "+ gamestateId);
			this.action = action;
//			writer.flush();
			goalState = true;
			return true;
		}
		if(newState) { // This is from result(s.a) and GroundGameAction.performAction - a new state is created and the opponent action has been performed on the given kb
			theState = theState+ "\n"+ "State testEnd new state true ";
			if(localAction != null) {
//				writer.println("State testEnd new state true "+ localAction.getActionSchema().getName());
				theState = theState+ "\n - my action: "+ localAction.getActionSchema().getName();
				myAction = localAction;
				this.action = myAction;
				this.actionSchema = myAction.getActionSchema();
				goalState = true;  // 
				buildPlan();
				return true;
			}else {  //This is when we create a plan based on opponent actions - there is no opponent action?!
//				functionRegistrar.getContext().clear();
				theState = theState+ "\n"+ "State testEnd creating a plan - no opponent action !!!";
				if (actionSelector != null) {
//					actionSelector.registerFunctions();
					if (determinedAction == null)
						determinedAction = actionSelector.selectBestAction();
					actionSelector.setDeterminedAction(determinedAction);
					myAction = determinedAction;
				}
				if (myAction == null)
					myAction = relevantMapActions.get("WhitePawn5_e3"); // Need a method to choose correct move
				// Based on available opponent actions what is the best move of the available moves of the player. We use actionSelecteor 
				plannedAction = myAction;
//				this.action = myAction;
//				writer.println("State testEnd new state true no action");
				theState = theState+ "\n"+"No repond action found";
				this.action = myAction;
				this.actionSchema = myAction.getActionSchema();
				goalState = true;
				return true;
			}
		}
		if (localAction != null) { // In this case The game state is created as a respons to opponent move and there are no context !!!
			nextAction = localAction; // Here we must empty relevant actions and add this action to the list !!!!
			relevantMapActions.clear();
			relevantActions.clear();
			relevantActions.add(localAction);
			String name = myAction.getActionSchema().getName();
			relevantMapActions.put(name, myAction);
			thePerceptor.setFirstAction(localAction);
			this.action = nextAction;
			return false; // true skaper ingen plan - 
		}
		nextAction = relevantMapActions.get("WhiteKnight1_c3");// Need a method to choose correct move based on the last opponent action.
		// And the chosen action must not be among the actions in the plan !!
		// to choose the best move
		this.action = nextAction;
		return true;
	}
	/**
	 * buildPlan
	 * This method build the next step in the plan
	 */
	private void buildPlan() {
		functionRegistrar.getContext().clear();
		relevantMapActions.clear();
		relevantActions.clear();
		if (actionSelector != null) {
			actionSelector.setTestKB(testKB);
			actionSelector.registernewFunctions(); // Use action selector with the new kb after applying effects of opponent action
			if (determinedAction == null)
				determinedAction = actionSelector.selectBestAction(); // This action is set when a planning procedure takes place from result(s.a) and GroundGameAction.performAction. (The testEnd procedure)
			actionSelector.setDeterminedAction(determinedAction);
//			plannedAction = actionSelector.selectBestAction(); // The next planned action in a plan Held in superclass
			plannedAction = determinedAction;
			relevantActions.add(myAction);
			String name = myAction.getActionSchema().getName();
			relevantMapActions.put(name, myAction);
			
		}
		if (plannedAction == null)
			plannedAction = relevantMapActions.get("WhitePawn1_a4"); // Need a method to choose correct move
		// Based on available opponent actions what is the best move of the available moves of the player. We use actionSelecteor 
//		plannedAction = myAction;
	}
	/**
	 * applyEffects
	 * This method makes changes to the kb based on the effects of the Action Schema
	 * @param testKB
	 * @param action
	 */
	public void applyEffects(ChessFolKnowledgeBase kb,GroundGameAction action) {
		if (action != null) {
			ActionSchema actionSchema = action.getActionSchema();
			for (Literal effect : actionSchema.getEffects()) {
		        if (effect.isNegativeLiteral()) {
		            kb.retract((AtomicSentence) effect.getAtomicSentence());
		        } else {
		            kb.tell((Sentence) effect.getAtomicSentence());
		        }
		        writer.println("Changes: "+effect.toString());
		        theState = theState +action.getActionSchema().getName() + "\napply effects Changes: "+effect.toString();
		    }
		}
		if (action == null) {
			writer.println("No Changes - no action found ");
	       theState = theState + "No Changes - no action found ";
		}
 
	}
	public String toString() {
		
		return theState;
		
	}
}
