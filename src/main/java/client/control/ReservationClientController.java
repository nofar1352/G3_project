package client.control;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;
import client.boundary.DispatcherView;
public class ReservationClientController {
    private final DispatcherView view;
    private BiFunction<Integer,List<Integer>,CompletableFuture<Boolean>> reserveRequest;
    private BiFunction<Integer,String,CompletableFuture<Boolean>> allocateRequest;
    public ReservationClientController(DispatcherView view){this.view=Objects.requireNonNull(view);}
    // Bind these functions to the shared OCSF protocol when available.
    public void connect(BiFunction<Integer,List<Integer>,CompletableFuture<Boolean>> reserveRequest,BiFunction<Integer,String,CompletableFuture<Boolean>> allocateRequest){this.reserveRequest=Objects.requireNonNull(reserveRequest);this.allocateRequest=Objects.requireNonNull(allocateRequest);}
    public void reserve(int taskId,List<Integer> resourceIds){if(reserveRequest==null){view.showError("Server connection not configured");return;}if(resourceIds==null||resourceIds.isEmpty()||new HashSet<>(resourceIds).size()!=resourceIds.size()){view.showError("Invalid resource selection");return;}send(()->reserveRequest.apply(taskId,List.copyOf(resourceIds)));}
    public void allocate(int taskId,String criterion){if(allocateRequest==null){view.showError("Server connection not configured");return;}send(()->allocateRequest.apply(taskId,criterion));}
    private void send(Supplier<CompletableFuture<Boolean>> request){CompletableFuture.supplyAsync(request).thenCompose(Function.identity()).whenComplete((ok,error)->{if(error!=null)view.showError(error.getMessage());else if(Boolean.TRUE.equals(ok))handleSuccess();else handleConflict("Reservation conflict or rejected request");});}
    public void handleConflict(String message){view.showConflict(message);}
    public void handleSuccess(){view.showResult(true);}
}
