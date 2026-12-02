import { denyReasonFor, isDenied, operationKey } from './nonExecutableOperations';

export { operationKey };

export function reasonForProps(props) {
  if (!props?.method || !props.path) return null;
  return denyReasonFor(props.method, props.path);
}

export function denyTryItOutPlugin() {
  return {
    statePlugins: {
      spec: {
        wrapActions: {
          execute: oriAction => args => {
            const { path, method } = args || {};
            if (isDenied(method, path)) return;
            return oriAction(args);
          },
        },
      },
    },
    wrapComponents: {
      OperationContainer: (Original, system) => {
        function OperationContainerWithDenyReason(props) {
          const reason = reasonForProps(props);
          if (!reason) {
            return system.React.createElement(Original, props);
          }
          return system.React.createElement(
            system.React.Fragment,
            null,
            system.React.createElement(Original, { ...props, allowTryItOut: false }),
            system.React.createElement(
              'div',
              { className: 'api-docs-deny-reason', 'data-testid': `deny-reason-${operationKey(props.method, props.path)}` },
              reason,
            ),
          );
        }
        OperationContainerWithDenyReason.prototype = { mapStateToProps: Original.prototype.mapStateToProps };
        return OperationContainerWithDenyReason;
      },
    },
  };
}
