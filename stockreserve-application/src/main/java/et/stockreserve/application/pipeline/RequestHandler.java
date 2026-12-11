package et.stockreserve.application.pipeline;

public interface RequestHandler<C, R> { R handle(C request); }
